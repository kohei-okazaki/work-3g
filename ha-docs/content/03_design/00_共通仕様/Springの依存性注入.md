# Springの依存性注入

`ha-api`、`ha-root-api`、`ha-dashboard`、`ha-batch` は、アプリケーションごとにSpring Bootがコンテキストを生成し、Beanの依存関係、スコープ、ライフサイクルを管理する。

- 必須の依存は、Spring管理のクラスのコンストラクタ引数または `@Bean` メソッドの引数で宣言する。依存先が複数ある場合は `@Qualifier` で実装を指定する。必須の依存を解決できない場合は、依存するBeanの生成時にエラーとして検出する。
- Spring管理外のクラスが依存を必要とする場合は、呼び出し元からコンストラクタやメソッドの引数で渡す。
- 任意の依存や利用時まで解決を遅らせる必要がある依存には、利用側で `ObjectProvider` の適用を検討する。Beanのスコープに沿って取得し、取得できない場合の動作は利用側で定義する。
- コンテキストをstaticフィールドに保持する方式は廃止した。Beanの生成や取得はアプリケーションごとのコンテキストのライフサイクルに従う。

[Issue #1281](https://github.com/kohei-okazaki/work-3g/issues/1281) の調査では、旧 `BeanLoader` の取得・初期化処理の呼び出し元は専用テストのみだった。Beanの未登録や候補の重複を `null` として扱う本番処理はなく、既存の呼び出し元を移行するための `ObjectProvider` の追加も不要だった。

起動テストでは、Webの3アプリケーションをサーブレットのテスト環境で、バッチを非Webのテスト環境で起動する。循環参照を禁止した状態で、代表的なコントローラーまたはジョブを注入できることを確認する。API・管理API・バッチはH2を使い、Flywayとバッチジョブの自動実行を抑止する。DashboardはTestcontainersで専用のMySQLを起動し、Flywayでマイグレーションを適用する。テスト用の `jdbc:tc:` URLに限り、TestcontainersのJDBCドライバを明示する。

## 機能の呼び出しとトランザクション

各 Web アプリの業務 Controller には、同じ機能パッケージで末尾の `Controller` を `Service` に置き換えた `@Service` 付き具象クラスをコンストラクタから注入する。たとえば `HealthInfoRegistController` は画面用の `HealthInfoRegistService` を、`HealthInfoRegistApiController` は API 用の `HealthInfoRegistApiService` を呼ぶ。各 Service が画面や API の型を変換する。`ha-api` の各業務 API Service は、対応する Controller と同じ要求型・応答型で [BaseAppApiService](../../../../ha-api/src/main/java/jp/co/ha/api/common/BaseAppApiService.java) を実装する。`checkRequest(request)` で利用権限を確認し、`execute(request, response)` で処理結果を応答に設定する。汎用 CSV 入出力と Excel 出力は共通層の契約を維持し、Dashboard の用途別実装を修飾子で選択する。注入先のフィールド名は [Service・Component の命名規則](../../../verification.md) に従う。業務判断、所有者の照合、複数の書き込み順序は `ha-business` の機能用 Service が担当する。外部サービスへのリクエスト型は通信契約として共有する。

- [BusinessConfig](../../../../ha-business/src/main/java/jp/co/ha/business/config/BusinessConfig.java) は機能別の `service` と `db.crud`、共通の健康指標計算を検出する。AI健康分析には日本時間の `Clock` を提供する。回復機能は専用の設定を必要とするため、[DashboardConfig](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java) で実装を明示的に登録する。
- 利用者とその設定、管理者と権限明細はそれぞれ機能用 Service から [UserWriteTransaction](../../../../ha-business/src/main/java/jp/co/ha/business/component/UserWriteTransaction.java) を使い、途中の失敗で一括してロールバックする。回復処理と通知キューは個別のトランザクション、ロック、分離レベルを維持する。
- 共有 CRUD は操作別のメソッドに読取専用・更新・ロールバックの指定を残す。業務側のトランザクションから呼ぶときは既存の境界に参加する。Mapper と日時設定の AOP は従来の登録先を使う。Batch のチャンクは Step が管理する。
- ファイル保存、HTTP、メールなどは DB のロールバック対象に含まれない。お知らせ削除は論理削除、本文削除、通知の順とし、問い合わせ登録は本文保存、管理行作成、通知の順とする。

### 複数の操作から利用する処理

| 操作 | 参照先 | 確認する処理 |
| --- | --- | --- |
| 健康情報の API 利用判定 | [HealthApiAccessService](../../../../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/HealthApiAccessService.java) | API キー、利用者の状態とパスの ID |
| 登録と管理者編集 | [HealthMeasurementCalculator](../../../../ha-business/src/main/java/jp/co/ha/business/healthinfo/calculator/HealthMeasurementCalculator.java) | BMI と標準体重の取得、範囲判定の違い |
| ダウンロードと一時保管 | [HealthFileStorageService](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/healthinfo/service/HealthFileStorageService.java) | 用途と認証済みの利用者ごとの保存先 |
| 管理画面の TOP | [RegistrationSummaryService](../../../../ha-business/src/main/java/jp/co/ha/business/top/service/RegistrationSummaryService.java) | 月ごとの利用者・健康情報の日別登録件数 |
| 管理メモ | [NoteManagementService](../../../../ha-business/src/main/java/jp/co/ha/business/note/service/NoteManagementService.java) | 管理行と本文の取得・更新、欠落時の扱い |
| 権限マスタ | [RoleCatalogService](../../../../ha-business/src/main/java/jp/co/ha/business/tools/service/RoleCatalogService.java) | 権限の取得条件 |
| 問い合わせ状態マスタ | [InquiryStatusMtSearchService](../../../../ha-business/src/main/java/jp/co/ha/business/tools/service/InquiryStatusMtSearchService.java) | 表示用の状態一覧 |

## パスワードの保存と照合

`BusinessConfig` が [PasswordConfig](../../../../ha-business/src/main/java/jp/co/ha/business/config/PasswordConfig.java) を読み込み、各コンテキストに共通設定の `PasswordEncoder` を登録する。Dashboard の `DashboardLoginCheck`、利用者登録・設定・回復処理、管理者登録・編集と認証マネージャーはこのBeanを使用する。管理APIの RootLoginFilter は認証マネージャーに照合を委ねる。[基本設計](../../02_basic-design/パスワードの保存と認証.md)

## 外部設定

各アプリケーションは `application-local.yml` または `application-dev.yml` の `spring.config.import` で、`ha-common` の [共通YAML](../../../../ha-common/src/main/resources/common.yml) と対象環境の `healthInfo.properties` を読み込む。Spring Bootは共通YAMLと同じ場所にある `common-local.yml` または `common-dev.yml` を、有効なプロファイルに応じて追加で読み込む。環境変数、システムプロパティ、コマンドライン引数による上書きは、Spring Bootのプロパティソース優先順位に従う。

内部APIの基底URLには末尾の `/` を含める。dev では、各 API を呼び出すアプリに ECS タスク定義から環境変数を渡し、`healthInfo.properties` に既定値を置かない。local では Docker Compose が各コンテナの接続先を渡し、環境変数が未設定の場合は `localhost` を使う。

| 設定キー | 環境変数 | dev での呼び出し元 |
| --- | --- | --- |
| `healthinfo.api.url` | `HEALTHINFO_API_URL` | Dashboard、Batch |
| `root.api.url` | `ROOT_API_URL` | Batch |
| `healthinfo.track.api.url` | `HEALTHINFO_TRACK_API_URL` | Batch |

Spring BootはJDBC URLからドライバを自動判定する。共通YAMLの `spring.datasource` にはHikariCPのプール設定だけを置き、接続情報として環境変数 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD` を参照する。ローカルではDocker Composeがリポジトリルートの `.env` から認証情報を渡す。devではECSがタスク定義の `secrets` でParameter StoreのSecureStringを参照し、DBパスワードを `SPRING_DATASOURCE_PASSWORD` に注入する。

暗号処理の実行時にParameter Storeから `/{環境}/crypt_mode`、`/{環境}/crypt_key`、`/{環境}/crypt_shift` を取得する。`{環境}` は `local` または `dev` で、`SecureString` の場合は復号した値を使用する。

| 登録元 | 設定Bean | キー |
| --- | --- | --- |
| `CommonConfig` | `SystemProperties` | `system.*` |
| `CommonConfig` | `AwsProperties` | `aws.*` |
| [`BedrockConfig` 経由の `AwsBedrockComponent`](Bedrock通信.md#登録と接続) | `BedrockProperties` | Dashboard と Batch の `aws.bedrock.*`。実通信を選び、登録前のバインドと範囲検査を通ったときだけ登録する |
| `BusinessConfig` | `HealthInfoProperties` | `reference.file.path`、`healthinfo.*`、`root.api.url` |
| [AI健康分析の利用条件](AI健康分析の同意と利用制限.md) | `AiHealthUsageProperties` | 新規生成の判定時だけ `ai-health.usage.*` を取得する。同意の `ai-health.consent-version` は別に読み込む |
| `RootConfig` | `ApplicationProperties` | `front.url`、`front.<画面>.page` |

各構成クラスが `@EnableConfigurationProperties` で設定Beanを登録し、既存キーからrecordへ直接バインドする。複数のキー階層にまたがる健康情報設定は、`@Name` で完全なキーを指定する。整数や真偽値はボックス型と `@NotNull` を組み合わせ、必須値の欠落を起動時に検出する。`system.env` は列挙型に変換し、未定義の環境名も起動時に検出する。`aws.region` はSpringの型変換を介してAWS SDKの `Region.of(String)` で解決する。

[Issue #1283](https://github.com/kohei-okazaki/work-3g/issues/1283) で調査した `PropertyReader` と独自の `@Property` は専用テストのみが使用していたため削除した。業務処理が実行時に扱うデータファイルは、各処理が従来のリーダーで読み込む。
