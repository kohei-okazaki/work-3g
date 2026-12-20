# Java・Spring Boot

`ha-pom/pom.xml` の BOM と各モジュールの POM・プロファイルから、実効の Spring Security、Framework、JJWT、MyBatis、ドライバーの版を確認する。Spring Security の参照版は Boot の版と個別に確認する。Springdocs では採用系列を指定し、結果に表示される版まで確認する。

| 入口 | 検証する経路 |
| --- | --- |
| `ha-dashboard` | `config/DashboardConfig.java` の回復用チェーンと通常チェーン → ログイン、`RecoveryVersionInterceptor`、`ha-business` の共通インターセプター → 画面 Controller、業務サービス、DB 所有者条件。フォームログイン、パスワード照合と移行、セッション固定、Cookie 属性、ログアウト、回復後の失効、CSRF 除外、Thymeleaf の非エスケープ出力を確認する。 |
| `ha-api` | 健康情報 Controller → `ha-api` の `healthinfo.service` → `ha-business` の `HealthApiAccessService` と登録・照会処理 → アカウント状態、API キー、利用者 ID、検索・更新条件。登録・参照・一括処理で認証と所有者の結び付けが維持されるか確認する。 |
| `ha-root-api` | `config/WebSecurityConfig.java` → JWT 発行・認可フィルター、`JwtSigningKeyProvider`、`AuthServiceImpl` → `contents/` 配下の各操作。署名済みの主体と役割、DB 上のアカウント状態、リクエスト先の対象 ID・操作権限の関係を確認する。JWT の共通観点は[共通セキュリティ](common-security.md)を使う。 |
| `ha-batch`、共通層 | ジョブ・ファイル入力 → Reader／Processor／Writer または Tasklet → `ha-business` の API・DB・AWS・Slack 呼び出し。起動権限、入力サイズとパス、処理対象の絞り込み、ログ、外部送信を確認する。 |

- `SecurityFilterChain` の順序、`securityMatcher`、URL・HTTP メソッド単位の許可、フォールバックの認証要件、フィルターの順番を追う。メソッド認可は有効化、アノテーション、呼び出し経路まで確認する。CORS のオリジン、資格情報、ヘッダーと CSRF の要否は、実際に使われる認証方式ごとに判断する。
- Bean Validation が実行される地点とネスト・コレクションへの適用、DTO への明示的な項目マッピング、信頼できない入力のデシリアライズ設定、例外ハンドラーのレスポンスとログを確認する。Actuator は公開エンドポイント、管理ポート、入口側のアクセス制御を実効プロファイルごとに確認する。
- `ha-business` の `RestClient` 等では URL の入力元、許可先、リダイレクト、TLS の証明書・ホスト名検証、接続制限、認証ヘッダーの付け替えを追う。
- 独自フィルターや認証処理を見つけた場合は、採用版の Spring Security 機能で維持できる契約と差分を確認する。Spring Security Test 等によるフィルター込みの認証・認可テストと、サービス・DB 層の所有者条件のテストを照合する。

公式資料は [Spring Security Servlet アーキテクチャ](https://docs.spring.io/spring-security/reference/servlet/architecture.html)、[Spring Security Testing](https://docs.spring.io/spring-security/reference/servlet/test/index.html)、[Spring Boot Actuator のエンドポイント](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html)を参照し、該当する版に切り替える。
