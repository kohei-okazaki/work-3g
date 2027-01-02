# ha-common

## 概要
健康管理アプリの共通ロジックを管理するプロジェクト

共通設定を読み込む Spring Boot アプリケーションでは、親 POM の `spring-boot-starter-aspectj` を使い、`AopAutoConfiguration` がクラスベースの AOP プロキシを構成する。

## 実装とテストの入口

[汎用処理](src/main/java/jp/co/ha/common/) を提供する。業務機能ごとの判定は [ha-business](../ha-business/README.md) に置く。

共通層の配置と依存は [CommonArchitectureTest](src/test/java/jp/co/ha/common/CommonArchitectureTest.java) で検査する。自作例外の継承は [ExceptionArchitectureTest](shared/src/test/java/jp/co/ha/architecture/ExceptionArchitectureTest.java) を[全 Java モジュールで実行する](../ha-pom/README.md#アーキテクチャの検証)。[Java の検証手順](../ha-docs/verification.md) を参照する。

一般利用者の回復メールは `AwsSesComponent.sendDashboardUserRecoveryMail` が [専用テンプレート](../ha-business/src/main/resources/templates/mail-templates/dashboard-user-recovery-template.ftl) を使用する。

## Amazon Bedrock の通信

[BedrockClient](src/main/java/jp/co/ha/common/aws/BedrockClient.java) は単発のテキスト推論を扱う。Dashboard と Batch が [BedrockConfig](src/main/java/jp/co/ha/common/config/BedrockConfig.java) を取り込み、local では [スタブ](src/main/java/jp/co/ha/common/aws/impl/StubBedrockClient.java)、dev では生成停止を既定にする。[実通信部品](src/main/java/jp/co/ha/common/aws/AwsBedrockComponent.java) は入力の検証後に AWS クライアントを遅延生成し、Spring 終了時に解放する。通信結果が不明な要求は再送しない。

`aws.bedrock` の通信・推論条件は [common.yml](src/main/resources/common.yml)、有効化・スタブ・モデル ID は [common-local.yml](src/main/resources/common-local.yml) と [common-dev.yml](src/main/resources/common-dev.yml) で管理する。

[ローカルでの切り替えと疎通試験](../ha-tools/bedrock/README.md) ・ [環境別設定の試験](src/test/java/jp/co/ha/common/aws/BedrockConfigurationTest.java)

[設定、応答と例外の契約](../ha-docs/content/03_design/00_共通仕様/Bedrock通信.md) ・ [SDK モック](src/test/java/jp/co/ha/common/aws/AwsBedrockComponentTest.java) ・ [HTTP モックによる再試行検査](src/test/java/jp/co/ha/common/aws/BedrockTransportTest.java)

## S3 の操作

[AwsS3Component](src/main/java/jp/co/ha/common/aws/AwsS3Component.java) は `AwsProperties#backet()` と `AwsAuthComponent` を使い、初回利用時にクライアントを作成して Spring 終了時に解放する。呼び出し元はキーの業務上の許可条件を検証する。

- `getS3ObjectByKey(key, maxBytes)` はキーで現行オブジェクトを取得し、宣言サイズと実読込量を上限内で照合してストリームを閉じる。従来の `getS3ObjectByKey(key)` が返すストリームは呼び出し元で閉じる。
- `findObjectETag` は指定キーに完全一致する現行版の ETag を返す。未存在だけが `null`。権限不足は例外として扱う。`matchesObject` は現行版の長さと内容を照合する。
- `putObjectConditionally` は ETag が `null` なら新規限定、指定時は一致する場合にだけ更新する。メディアタイプを指定し、ACL は付けない。既存の `putFile` は従来の ACL を維持する。

## 外部 API のクエリ生成

`BaseApi` は GET のリクエストクラスが宣言するフィールドを対象に、`@JsonProperty` の値をクエリ名とし、getter で読み取った値を送信する。`BaseEnum` は `getValue()` のコード値を使用し、その他の値は `toString()` で文字列化する。値が `null` の項目は省略し、空文字は `name=` として送信する。

DTO にはエンコード前の値を設定する。クエリ名と値を UTF-8 でエンコードし、`UriComponentsBuilder` で既存のクエリに追加する。接続先 URL に含まれるエンコード済みのパスやクエリは既存のエスケープを使う。

## 依存関係
以下のJavaプロジェクトからの呼び出しを許容
- ha-api
- ha-batch
- ha-business
- ha-dashboard
- ha-db
- ha-root-api
