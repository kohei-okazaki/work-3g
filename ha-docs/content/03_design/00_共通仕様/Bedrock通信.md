# Amazon Bedrock の共通通信

[AI健康分析の基本設計](../../02_basic-design/07_common/AI健康分析.md) ・ [要件と担当範囲](../../01_requirements/要件トレーサビリティ.md#ai健康分析) ・ [Spring の外部設定](Springの依存性注入.md#外部設定)

## 利用範囲

Dashboard の手動分析と Batch の定期分析で共用する [BedrockClient](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockClient.java) に #1397 で同期通信、#1398 でスタブと環境別の切り替えを実装した。アプリの起動だけでは推論しない。[ローカルの動作確認](../../../../ha-tools/bedrock/README.md)には専用ツールを使う。[同意・費用枠と送信許可](AI健康分析の同意と利用制限.md)は #1401 で実装した。[送信内容と回答の検証](AI健康分析の生成と回答検証.md)は #1402、各処理の呼び分け・保存と重複制御は #1403 が担当する。

[親 POM](../../../../ha-pom/pom.xml) の AWS SDK v2 BOM で [ha-common](../../../../ha-common/pom.xml) の `bedrockruntime` を管理する。[AwsBedrockComponent](../../../../ha-common/src/main/java/jp/co/ha/common/aws/AwsBedrockComponent.java) が [Converse](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_runtime_Converse.html) の SDK 型と例外を扱う。外部公開 API の追加はない。

## 登録と接続

[Dashboard](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/Application.java) と [Batch](../../../../ha-batch/src/main/java/jp/co/ha/batch/Application.java) だけが [BedrockConfig](../../../../ha-common/src/main/java/jp/co/ha/common/config/BedrockConfig.java) を取り込む。一般 API と管理 API は設定値にかかわらず推論クライアントを登録しない。

| enabled | stubflag | 登録内容 |
| --- | --- | --- |
| false | 任意 | 新規生成停止。推論クライアントなし |
| true | true | [スタブ](../../../../ha-common/src/main/java/jp/co/ha/common/aws/impl/StubBedrockClient.java)のみ。認証取得・SDK クライアント生成・送信なし |
| true | false | [接続条件](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockConnectionCondition.java)を満たすときだけ実通信部品と [BedrockProperties](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockProperties.java) を登録 |

設定が上の組み合わせに該当しない場合も停止する。実通信は local・dev に限定する。test・ci プロファイル、JUnit Jupiter を含むクラスパス、`CI` が空・false 以外、`CODEBUILD_BUILD_ID` がある環境では実通信を選べない。テストではスタブまたは SDK・HTTP のモックを使う。停止するのは新規生成だけで、保存済み結果の照会処理（#1403）は推論クライアントの有無に依存させない。

実通信を選択した場合の動作は次のとおり。

1. 入力と通信設定を検査し、初回の有効な要求で [AwsAuthComponent](../../../../ha-common/src/main/java/jp/co/ha/common/aws/AwsAuthComponent.java) の `getProvider()` を呼ぶ。local は `ProfileCredentialsProvider`、dev は `DefaultCredentialsProvider` を使う。リージョンは [共通設定](../../../../ha-common/src/main/resources/common.yml) の `aws.region` を継承する。
2. `Apache5HttpClient` のビルダーを SDK に渡す。クライアントの初期化を同期し、通信時はロックを持たず、同じクライアントを再利用する。
3. [Spring の終了処理](https://docs.spring.io/spring-framework/reference/core/beans/annotation-config/postconstruct-and-predestroy-annotations.html)で生成済みのクライアントと接続プールを解放する。

## 通信設定

Dashboard と Batch は `aws.bedrock` 配下の10項目を [common.yml](../../../../ha-common/src/main/resources/common.yml) と環境別の [common-local.yml](../../../../ha-common/src/main/resources/common-local.yml)・[common-dev.yml](../../../../ha-common/src/main/resources/common-dev.yml) だけで管理する。`.env` と Compose では定義せず、Java 側にも既定値を持たせない。時間はミリ秒単位で、[SDK のタイムアウト](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/timeouts.html)と HTTP のタイムアウトを別々に設定する。

| キー | 設定ファイル | 既定値・用途 |
| --- | --- | --- |
| `enabled` | 環境別 | local は true、dev は false |
| `stubflag` | 環境別 | local は true、dev は false |
| `model-id` | 環境別 | local は `amazon.nova-lite-v1:0`、dev は空 |
| `connection.timeout` | `common.yml` | 3000、接続待ち |
| `socket.timeout` | `common.yml` | 25000、ソケット読取待ち |
| `api-call-attempt-timeout` | `common.yml` | 30000、1試行全体 |
| `api-call-timeout` | `common.yml` | 35000、待機を含む全試行の合計 |
| `max-attempts` | `common.yml` | 1、初回を含めて1〜3回 |
| `max-tokens` | `common.yml` | 1000、1要求の出力上限 |
| `temperature` | `common.yml` | `null` の場合は送信しない。指定時は0〜1 |

`aws.region` は既存の `AwsProperties` から取得する。実通信は `ap-northeast-1` から [Nova Lite](https://docs.aws.amazon.com/bedrock/latest/userguide/model-card-amazon-nova-lite.html) を東京で直接指定するか、[Nova 2 Lite](https://docs.aws.amazon.com/bedrock/latest/userguide/model-card-amazon-nova-2-lite.html) の国内プロファイル `jp.amazon.nova-2-lite-v1:0` を指定する場合に限る。出力上限はそれぞれ1〜10,000、1〜64,000。国外を含む APAC・Global プロファイルへの切り替えは認めない。

接続・ソケットはともに正で1試行の時間以下、1試行は全体の時間以下とする。実通信設定のバインドを登録前に検査し、モデルや必須の通信設定の欠落、数値変換失敗、範囲外では設定値を出力せず新規生成を止める。既存アプリと他の AWS サービスは引き続き利用できる。

## 送信と応答

実通信の [BedrockRequest](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockRequest.java) は `BedrockProperties.request` で設定値から作成できる。`converse` はモデル ID・温度が設定と一致し、最大出力が1以上かつ設定上限以下であることを認証前に確認する。システム文は `system`、発言は `messages` の1件の `user` として送り、両方を必須とする。推論先の許可と費用枠は呼び出し前に確認する。

スタブは単独の疎通確認には固定例を、健康分析には各分野の先頭の事実と不足名を使った[8項目の JSON](../../02_basic-design/07_common/AI健康分析.md#送信と回答の検証)をテキスト1個、`end_turn`、`stub=true`、各トークン数0、リクエスト ID なしで返す。実費と実通信枠の集計から除外する。データ不足・不正 JSON・空回答・途中終了・タイムアウト・スロットリングはテスト専用の HTTP モックで再現し、dev に異常系の切替設定を設けない。

[BedrockResponse](../../../../ha-common/src/main/java/jp/co/ha/common/aws/BedrockResponse.java) には以下を返す。

- `blocks` は順序と種類を保ち、テキスト以外の本文を渡さない。`text()` はテキスト部分を順に連結する。出力やメッセージがない応答では空リストと空文字列を返す。
- `stopReason` は未知の値も原値を保つ。入力・出力・合計の各トークン数、AWS リクエスト ID は取得した値だけを返し、未取得は null とする。実通信の `stub` は false。
- 空や途中終了でも受信した使用量は返す。連結結果だけで採否を決めず、[業務側の検証](../../02_basic-design/07_common/AI健康分析.md#送信と回答の検証)で通常完了と単一テキスト等を確認する。`withoutContent()` で本文を落として精算用の情報を渡す。`hasValidUsage()` で入出力・合計を照合し、使用量不明を無課金とみなさない。

## 失敗と再試行

[共通エラーコード](../../../../ha-common/src/main/java/jp/co/ha/common/exception/CommonErrorCode.java) を持つ `SystemException` を返す。

| コード | 判定 | 呼び出し側の扱い |
| --- | --- | --- |
| CE0048 | 入力・設定不備、認証プロバイダーやクライアントの初期化失敗、AccessDenied、Validation、ResourceNotFound、認証拒否（401・403） | 設定・権限・要求を確認する |
| CW0049 | ThrottlingException による明示的な拒否 | 後続の受付を間引く。同じ処理に業務側で再試行を重ねない |
| CE0050 | ModelTimeout、ServiceUnavailable、SDK の通信断、応答読取失敗、その他の受理不明な失敗 | 課金と結果を保留し、照合まで再送しない |

[SDK の再試行](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/retry-strategy.html)は既定で0回。回数を増やしても、SDK の既定条件を外し、ThrottlingException だけにバックオフ付きの再試行を許可する。同じ 429 の ModelNotReady、タイムアウト、5xx は再試行しない。

## ログと検証

通信部品は送受信本文と認証情報を記録しない。SDK 例外の原因や詳細は共通例外に保持しない。要求・応答・個別ブロックは文字列化と共通ロガーのフィールド出力から除外する。[SDK のログ](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/logging-slf4j.html)は WARN、Apache HTTP の本文とヘッダーの出力は共通設定で OFF とする。実通信時はこれらのデバッグ出力を有効にしない。[dev の Terraform](../../../../ha-infra/terraform/README.md#dev-の-ai-健康分析)ではモデル呼び出しログを有効化しない。実通信前にアカウントとリージョンの実設定を確認し、本文が保存される場合は停止を維持する。

[設定・ライフサイクル](../../../../ha-common/src/test/java/jp/co/ha/common/aws/AwsClientConfigurationTest.java)、[DTO・例外の変換](../../../../ha-common/src/test/java/jp/co/ha/common/aws/AwsBedrockComponentTest.java)、[SDK の送信回数と出力検査](../../../../ha-common/src/test/java/jp/co/ha/common/aws/BedrockTransportTest.java)を JUnit で確認する。SDK または HTTP を差し替え、Bedrock へは接続しない。[依存方向の検査](../../../../ha-common/src/test/java/jp/co/ha/common/CommonArchitectureTest.java)で Bedrock SDK の参照先を通信部品に限定する。

[環境別の登録条件](../../../../ha-common/src/test/java/jp/co/ha/common/aws/BedrockConfigurationTest.java)は実際の YAML を読み、[スタブの試験](../../../../ha-common/src/test/java/jp/co/ha/common/aws/impl/StubBedrockClientTest.java)は回答の型、長さ、件数、無課金を示す値を確認する。
