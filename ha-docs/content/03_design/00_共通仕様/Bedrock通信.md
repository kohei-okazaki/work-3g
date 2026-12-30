# Amazon Bedrock の共通通信

[AI健康分析の基本設計](../../02_basic-design/07_common/AI健康分析.md) ・ [要件と担当範囲](../../01_requirements/要件トレーサビリティ.md#ai健康分析) ・ [Spring の外部設定](Springの依存性注入.md#外部設定)

## 利用範囲

Dashboard の手動分析と Batch の定期分析で共用する [BedrockClient](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockClient.java) の同期通信を #1397 で実装した。現時点ではアプリからの呼び出し経路はない。スタブと環境別の切り替えは #1398、同意・費用枠は #1401、送信内容と回答の検証は #1402、送信許可・保存と重複制御は #1403 が担当する。

[親 POM](../../../../ha-pom/pom.xml) の AWS SDK v2 BOM で [ha-common](../../../../ha-common/pom.xml) の `bedrockruntime` を管理する。[AwsBedrockComponent](../../../../ha-common/src/main/java/jp/co/ha/common/aws/AwsBedrockComponent.java) が [Converse](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_runtime_Converse.html) の SDK 型と例外を扱う。外部公開 API の追加はない。

## 登録と接続

`aws.bedrock.enabled=true` と `aws.bedrock.stubflag=false` が両方明示された場合に実通信の Bean と [BedrockProperties](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockProperties.java) を登録する。片方でも未指定、無効、スタブ選択のときは実通信用の設定を読み込まない。リポジトリの既定設定では実通信を有効にしない。

1. 入力と通信設定を検査し、初回の有効な要求で [AwsAuthComponent](../../../../ha-common/src/main/java/jp/co/ha/common/aws/AwsAuthComponent.java) の `getProvider()` を呼ぶ。local は `ProfileCredentialsProvider`、dev は `DefaultCredentialsProvider` を使う。リージョンは [共通設定](../../../../ha-common/src/main/resources/common.yml) の `aws.region` を継承する。
2. `Apache5HttpClient` のビルダーを SDK に渡す。クライアントの初期化を同期し、通信時はロックを持たず、同じクライアントを再利用する。
3. [Spring の終了処理](https://docs.spring.io/spring-framework/reference/core/beans/annotation-config/postconstruct-and-predestroy-annotations.html)で生成済みのクライアントと接続プールを解放する。

## 通信設定

以下は `aws.bedrock` 配下のキー。時間はミリ秒単位で、[SDK のタイムアウト](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/timeouts.html)と HTTP のタイムアウトを別々に設定する。

| キー | 既定値 | 用途 |
| --- | ---: | --- |
| `connection.timeout` | 3000 | 接続待ち |
| `socket.timeout` | 25000 | ソケット読取待ち |
| `api-call-attempt-timeout` | 30000 | 1試行全体 |
| `api-call-timeout` | 35000 | 待機を含む全試行の合計 |
| `max-attempts` | 1 | 初回を含めて1〜3回 |
| `max-tokens` | 1000 | 各要求の出力トークン数の上限 |

接続・ソケットはともに正で1試行の時間以下、1試行は全体の時間以下とする。出力上限も正とする。不正な値や上限を超える要求は認証前に拒否する。実通信を明示したときに数値に変換できない値があれば Spring の設定バインドで失敗する。

## 送信と応答

`converse` は [BedrockRequest](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockRequest.java) のモデル ID または推論プロファイル ID、システム文、ユーザー発言を必須とする。システム文は `system`、発言は `messages` の1件の `user` として送る。最大出力は1以上かつ設定上限以下。温度は対応を確認したモデルだけに0〜1で指定し、未指定時は送らない。推論先の国内経路・モデルの許可と費用枠は呼び出し前に確認する。別モデルへの切り替えは行わない。

[BedrockResponse](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockResponse.java) には以下を返す。

- `blocks` は順序と種類を保ち、テキスト以外の本文を渡さない。`text()` はテキスト部分を順に連結する。出力やメッセージがない応答では空リストと空文字列を返す。
- `stopReason` は未知の値も原値を保つ。入力・出力・合計の各トークン数、AWS リクエスト ID は取得した値だけを返し、未取得は null とする。実通信の `stub` は false。
- 空や途中終了でも受信した使用量は返す。連結結果だけで採否を決めず、[業務側の検証](../../02_basic-design/07_common/AI健康分析.md#送信と回答の検証)で通常完了と単一テキスト等を確認する。使用量不明を無課金とみなさない。

## 失敗と再試行

[共通エラーコード](../../../../ha-common/src/main/java/jp/co/ha/common/exception/CommonErrorCode.java) を持つ `SystemException` を返す。

| コード | 判定 | 呼び出し側の扱い |
| --- | --- | --- |
| CE0048 | 入力・設定不備、認証プロバイダーやクライアントの初期化失敗、AccessDenied、Validation、ResourceNotFound、認証拒否（401・403） | 設定・権限・要求を確認する |
| CW0049 | ThrottlingException による明示的な拒否 | 後続の受付を間引く。同じ処理に業務側で再試行を重ねない |
| CE0050 | ModelTimeout、ServiceUnavailable、SDK の通信断、応答読取失敗、その他の受理不明な失敗 | 課金と結果を保留し、照合まで再送しない |

[SDK の再試行](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/retry-strategy.html)は既定で0回。回数を増やしても、SDK の既定条件を外し、ThrottlingException だけにバックオフ付きの再試行を許可する。同じ 429 の ModelNotReady、タイムアウト、5xx は再試行しない。

## ログと検証

通信部品は送受信本文と認証情報を記録しない。SDK 例外の原因や詳細は共通例外に保持しない。要求・応答・個別ブロックは文字列化と共通ロガーのフィールド出力から除外する。[SDK のログ](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/logging-slf4j.html)は WARN、Apache HTTP の本文とヘッダーの出力は共通設定で OFF とする。実通信時はこれらのデバッグ出力を有効にしない。AWS 側のモデル呼び出しログは #1406 で別途確認する。

[設定・ライフサイクル](../../../../ha-common/src/test/java/jp/co/ha/common/aws/AwsClientConfigurationTest.java)、[DTO・例外の変換](../../../../ha-common/src/test/java/jp/co/ha/common/aws/AwsBedrockComponentTest.java)、[SDK の送信回数と出力検査](../../../../ha-common/src/test/java/jp/co/ha/common/aws/BedrockTransportTest.java)を JUnit で確認する。SDK または HTTP を差し替え、Bedrock へは接続しない。[依存方向の検査](../../../../ha-common/src/test/java/jp/co/ha/common/CommonArchitectureTest.java)で Bedrock SDK の参照先を通信部品に限定する。
