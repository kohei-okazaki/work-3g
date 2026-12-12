# Springの依存性注入

`ha-api`、`ha-root`、`ha-dashboard`、`ha-batch` は、アプリケーションごとにSpring Bootがコンテキストを生成し、Beanの依存関係、スコープ、ライフサイクルを管理する。

- 必須の依存は、Spring管理のクラスのコンストラクタ引数または `@Bean` メソッドの引数で宣言する。依存先が複数ある場合は `@Qualifier` で実装を指定する。必須の依存を解決できない場合は、依存するBeanの生成時にエラーとして検出する。
- Spring管理外のクラスが依存を必要とする場合は、呼び出し元からコンストラクタやメソッドの引数で渡す。
- 任意の依存や利用時まで解決を遅らせる必要がある依存には、利用側で `ObjectProvider` の適用を検討する。Beanのスコープに沿って取得し、取得できない場合の動作は利用側で定義する。
- コンテキストをstaticフィールドに保持する方式は廃止した。Beanの生成や取得はアプリケーションごとのコンテキストのライフサイクルに従う。

[Issue #1281](https://github.com/kohei-okazaki/work-3g/issues/1281) の調査では、旧 `BeanLoader` の取得・初期化処理の呼び出し元は専用テストのみだった。Beanの未登録や候補の重複を `null` として扱う本番処理はなく、既存の呼び出し元を移行するための `ObjectProvider` の追加も不要だった。

起動テストでは、Webの3アプリケーションをサーブレットのテスト環境で、バッチを非Webのテスト環境で起動する。循環参照を禁止した状態で、代表的なコントローラーまたはジョブを注入できることを確認する。API・管理API・バッチはH2を使い、Flywayとバッチジョブの自動実行を抑止する。DashboardはTestcontainersで専用のMySQLを起動し、Flywayでマイグレーションを適用する。テスト用の `jdbc:tc:` URLに限り、TestcontainersのJDBCドライバを明示する。

## パスワードの保存と照合

`BusinessConfig` が [PasswordConfig](../../../ha-business/src/main/java/jp/co/ha/business/config/PasswordConfig.java) を読み込み、各コンテキストに共通設定の `PasswordEncoder` を登録する。Dashboard の `LoginCheck`、利用者登録・設定・回復処理、管理者登録・編集と認証マネージャーはこのBeanを使用する。管理APIのJWTフィルターは認証マネージャーに照合を委ねる。[基本設計](../02_basic-design/パスワードの保存と認証.md)

## 外部設定

各アプリケーションは `application-local.yml` または `application-dev.yml` の `spring.config.import` で、`ha-common` の [共通YAML](../../../ha-common/src/main/resources/common.yml) と対象環境の `healthInfo.properties` を読み込む。Spring Bootは共通YAMLと同じ場所にある `common-local.yml` または `common-dev.yml` を、有効なプロファイルに応じて追加で読み込む。環境変数、システムプロパティ、コマンドライン引数による上書きは、Spring Bootのプロパティソース優先順位に従う。

Spring BootはJDBC URLからドライバを自動判定する。共通YAMLの `spring.datasource` にはHikariCPのプール設定だけを置き、接続情報として環境変数 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD` を参照する。ローカルではDocker Composeがリポジトリルートの `.env` から認証情報を渡す。devではECSがタスク定義の `secrets` でParameter StoreのSecureStringを参照し、DBパスワードを `SPRING_DATASOURCE_PASSWORD` に注入する。

暗号処理の実行時にParameter Storeから `/{環境}/crypt_mode`、`/{環境}/crypt_key`、`/{環境}/crypt_shift` を取得する。`{環境}` は `local` または `dev` で、`SecureString` の場合は復号した値を使用する。

| 登録元 | 設定Bean | キー |
| --- | --- | --- |
| `CommonConfig` | `SystemProperties` | `system.*` |
| `CommonConfig` | `AwsProperties` | `aws.*` |
| `BusinessConfig` | `HealthInfoProperties` | `reference.file.path`、`healthinfo.*`、`root.api.url` |
| `RootConfig` | `ApplicationProperties` | `front.url`、`front.<画面>.page` |

各構成クラスが `@EnableConfigurationProperties` で設定Beanを登録し、既存キーからrecordへ直接バインドする。複数のキー階層にまたがる健康情報設定は、`@Name` で完全なキーを指定する。整数や真偽値はボックス型と `@NotNull` を組み合わせ、必須値の欠落を起動時に検出する。`system.env` は列挙型に変換し、未定義の環境名も起動時に検出する。`aws.region` はSpringの型変換を介してAWS SDKの `Region.of(String)` で解決する。

[Issue #1283](https://github.com/kohei-okazaki/work-3g/issues/1283) で調査した `PropertyReader` と独自の `@Property` は専用テストのみが使用していたため削除した。業務処理が実行時に扱うデータファイルは、各処理が従来のリーダーで読み込む。
