# 業務用語と命名規約

[用語集](../../ha-docs/content/01_requirements/00_system/用語集.md) と [DB 規約](database.md) を基準にする。画面を操作する人と処理対象を区別し、呼び出し先の Mapper、参照テーブル、取得結果の型で判断する。

| 用途 | 一般利用者 | 管理者のログイン情報 |
| --- | --- | --- |
| 業務用語 | DashboardUser | RootLogin |
| テーブル | DASHBOARD_USER_INFO | ROOT_LOGIN_INFO |
| Entity と変数 | `DashboardUserInfo dashboardUserInfo` | `RootLoginInfo rootLoginInfo` |
| 業務上の変数 | `dashboardUser` | `rootLogin` |
| 定数の接頭辞 | `DASHBOARD_USER_` | `ROOT_LOGIN_` |
| Java パッケージ | `dashboarduser` | `rootlogin` |
| 画面ディレクトリ | `dashboard-user` | `root-login` |
| スネークケース | `dashboard_user` | `root_login` |

- 登録・設定・回復、健康情報の所有者、管理画面での一般利用者一覧・編集・登録数集計には DashboardUser を使う。管理者本人の認証・セッション照合には RootLogin を使い、認証用の `AuthInfo` は `rootAuthInfo` とする。
- Entity 変数は型名の先頭を小文字にする。複数の役割があれば `currentDashboardUserInfo` のように区別する。部分取得用 DTO は `DashboardUserRecoveryInfo`、応答は `DashboardUserResponse` のように用途を明記する。
- [Java](java.md) と [Spring](spring.md) に従い、業務名と操作に Controller、Service、Request、Response、Form などを付ける。例は `DashboardUserRecoveryService`、`RootLoginController`。すべての型に Info を付けない。メソッドは `findActiveDashboardUser` のように操作と対象を表す。
- 新しい機能パッケージと画面ディレクトリには表の形式を使う。既存の機能別配置、共通 CRUD、テーブル別 Mapper の規約を優先する。[Vue](vue.md) の変数・関数やテストにも同じ業務用語を使う。
- 利用者を一括して Account と呼ばない。共通処理では権限、認証情報、送信要求などの対象を示す。AWS Account ID、Spring Security の `isAccountNonLocked`、アイコン名など外部固有の識別子はそのまま使う。
- 明示的な仕様変更がない限り、既存の URL、JSON キー、エラーコード、外部設定、保存済み識別子は互換性を保つ。`@JsonProperty("user")` と `dashboardUserResponse` のように境界で対応付ける。テンプレートと公開 URL、定数名と外部値を別々に検証する。

## 一般利用者 ID

`DASHBOARD_USER_INFO.SEQ_USER_ID` と同じ意味の識別子は、他テーブルの所有者や管理画面の操作対象でも次の名称を使う。管理者のログイン ID や別の主キーは対象外。テスト、コメント、設計例にも適用する。

| 対象 | 名前 |
| --- | --- |
| Java のフィールド、変数、引数、record、Map のプロパティ | `seqUserId`、`getSeqUserId()`、`setSeqUserId()`。定数は `SEQ_USER_ID` |
| メソッド名と Mapper の SQL ID | `findActiveBySeqUserId` など、識別子部分を `SeqUserId` とする |
| MyBatis | `@Param("seqUserId") Long seqUserId`、`#{seqUserId}`、`property="seqUserId"` |
| SQL 列と別名 | `seq_user_id`。既存の大文字表記は `SEQ_USER_ID` |
| API のパス・クエリ・リクエスト・レスポンス、Python の引数・変数・辞書キー | `seq_user_id` |
| JavaScript・TypeScript の内部変数、Thymeleaf・FreeMarker | `seqUserId` |

同じスコープで値を区別するときは `rawSeqUserId`、`recoverySeqUserId` のように役割を添える。改名時は Mapper XML、文字列キー、テンプレート、呼び出し側と API 契約を合わせて確認する。
