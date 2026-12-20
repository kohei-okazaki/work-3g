# Javaモジュールのセキュリティ対応計画

優先度と現行実装の根拠は [仕様・調査結果](spec.md)、実施順と検証は [タスク](tasks.md) を参照。

## 初動

1. **SEC-03** 過去のログの閲覧権限、保存先、対象期間を確認し、必要に応じて保全する。資格情報の値は転記せず、影響に応じてパスワードの再設定や管理JWT・APIキーの失効と再発行を行う。管理 API の監査ログは操作、結果、相関ID、必要最小限の主体識別子を明示して記録する。共通 API 通信ログ、例外、外部通知への資格情報の出力も点検する。 [OWASP Logging Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html)
2. **SEC-01・SEC-02** 恒久修正まで、パスワード再設定と管理者の公開登録・権限変更へのアクセスを必要な範囲で停止または制限する。管理者の追加・権限・停止状態とパスワード再設定の変更履歴を、利用できる監査情報で確認する。制限を適用する環境では運用担当者の本人確認による代替手段と、解除条件を決める。
3. **SEC-09** 実行環境のTomcat機能と配布済みバージョンを早期に確認する。該当機能が外部から到達可能な場合は優先度を引き上げる。 [Apache Tomcatの公式情報](https://tomcat.apache.org/security-11.html)

## 実装方針

### パスワード再設定と保存方式

- **SEC-01** `UserRecoveryController` の更新処理をトランザクション境界のあるサービスへ移す。暗号学的乱数の回復トークンを発行し、サーバー側にダイジェスト、有効期限、対象利用者、消費状態を保持する。メールの照合後は、対象利用者に結び付いた回復状態を同じセッションだけに付与する。パスワード更新と条件付きトークン消費を同一トランザクションにし、更新にはDB由来の利用者情報を使う。既存の多重送信制御は画面操作の補助として扱う。 [OWASP Forgot Password Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html)
- 回復完了時に既存セッションを失効させる。未登録アドレスと登録済みアドレスに同じ受付応答を返し、対象アカウントと送信元を考慮した発行制限を設ける。旧方式で発行済みの回復リンクは切替時に無効化し、再発行を案内する。URLや確認画面に出る認証情報を減らし、メールリンクのトークンをアクセスログやリファラへ流さない構成にする。
- **SEC-06** [#1279 の方針](../1279/plan.md) に従い、一般ユーザと管理者に共通の `DelegatingPasswordEncoder` を導入し、BCryptだけを有効にする。旧SHA-256の併用・再ハッシュは行わない。 [Spring Security Password Storage](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html)・[OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)

### 管理 API の認可と認証失効

- **SEC-02** 管理 API の全操作について、主体、対象リソース、HTTPメソッドごとの認可表を作る。案では `00` は管理者アカウントの管理、`01` は許可した照会、`02` は明示した業務データの更新に対応させる。ロールの組み合わせ、個人情報への参照権限、初期管理者の払い出しは運用担当者と確定する。公開例外を必要なメソッドのログインとヘルスチェックに絞り、許可ルールに該当しない操作は拒否する。画面側は401・403と管理者による利用者作成に合わせる。 [Spring SecurityのHTTP認可](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)
- **SEC-08** `JwtConfig` で署名・有効期限・発行者・用途を確認し、主体の最新のアカウント状態と権限を取得する。パスワードの更新・アカウント停止で認証バージョンを更新し、発行済みトークンを失効させる。署名鍵の切替手順と旧トークンの終了時点を決める。SSMの署名鍵を参照する環境では、実行ロールに必要なパラメーターの取得権限を限定する。 [Spring Security の JWT 検証](https://docs.spring.io/spring-security/reference/7.2/servlet/oauth2/resource-server/jwt.html)・[AWS Parameter Store のアクセス管理](https://docs.aws.amazon.com/systems-manager/latest/userguide/parameter-store-setting-up.html#sysman-paramstore-access)

### お知らせ表示、健康情報 API、ブラウザー保護

- **SEC-04** お知らせで必要な書式、リンクのスキーム、属性を許可リストとして定義する。管理 API で保存前にHTMLを無害化し、ダッシュボードで既存データも保護できるよう表示時にも同じ方針を適用する。対象となる既存S3本文は件数と表示差分を事前確認し、必要に応じて書き換える。 [Thymeleaf 3.1のHTML出力](https://www.thymeleaf.org/doc/tutorials/3.1/usingthymeleaf.html#unescaped-text)・[OWASP XSS Prevention Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html)
- **SEC-05** 管理者向け利用者一覧の `api_key` を廃止し、画面では必要な識別情報だけを表示する。利用者キーを独立した乱数で発行し、利用者本人の認証後に発行・再発行・失効できるようにする。サーバー側の照合にはダイジェストを使う。DBから利用者キーを取り出して送る `ha-dashboard` と `ha-batch` は、認証済みの利用者コンテキストや処理対象の制約を引き継げるサービス認証へ移す。外部利用者の移行では、キーが漏えいしたアカウントを先行失効し、その他の既存クライアントには期限付きの再発行期間を設定する。 [HealthInfoFileRegistWriter](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-batch/src/main/java/jp/co/ha/batch/healthInfoFileRegist/HealthInfoFileRegistWriter.java#L92)・[AWS API Gateway の API キー運用指針](https://docs.aws.amazon.com/apigateway/latest/developerguide/api-gateway-api-usage-plans.html#apigateway-usage-plans-best-practices)
- **SEC-07** ダッシュボードのCSRF保護を有効化し、ログアウトをトークン付きPOSTに変更する。Thymeleafフォーム、AJAX、multipart、公開のログイン・登録・回復画面を同時に更新する。TLS終端と直接経路も確認する。リポジトリではダッシュボードのポートをインターネットへ公開し、内部の健康情報 API はHTTPを指定している。実環境でも資格情報が平文経路を通る場合は、TLSによる保護と直接経路の制限を先行する。その上でセッションCookieの `Secure`、`HttpOnly`、`SameSite` を利用経路に合わせて確認する。 [Spring SecurityのCSRF保護](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)・[ダッシュボードの公開設定](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-infra/terraform/01_applications/modules/security_groups.tf#L95)・[内部URL定義](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-infra/terraform/01_applications/modules/locals.tf#L49)・[AWS ALBのHTTPSリスナー](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/create-https-listener.html)

### 依存関係とリリース

- **SEC-09** 修正版を含む互換性のあるSpring Boot BOMを優先する。先にTomcatだけの対応が必要な場合は、親POMの依存管理でTomcat関連アーティファクトのバージョンを揃え、アプリ別の依存ツリーと提供用JARで確認する。該当CVEに加え、新たなバージョンの公式警告と機能条件も確認する。Tomcatは全Javaモジュールの依存ツリーに現れる。HTTPで提供する `ha-root`、`ha-api`、`ha-dashboard` を優先し、`web-application-type: none` の `ha-batch` も成果物で確認する。
- CIで解決済みの直接・推移依存関係を検査し、CVE、対象バージョン、実環境の利用条件、対応期限を記録する。ランタイム依存に加え、ビルドプラグイン・テスト依存の確認方法も定める。 [OSV-Scannerの対応形式](https://google.github.io/osv-scanner/supported-languages-and-lockfiles/)・[Springセキュリティアドバイザリー](https://spring.io/security/)
- 先に互換性のあるDB変更を適用し、API・画面・バッチを段階配布する。権限を厳格化する配布前に有効な管理者を確認する。JWTの切替時は再ログインを案内する。障害時に旧ビルドへ戻す場合も公開制限と本文ログの停止を維持し、失効済み資格情報を復活させない。SEC-06は旧方式との互換性がないため、アプリとDBを一緒に切り替える。[復旧手順](../1279/plan.md)を参照する。

## 調査時の検証

- Maven 3.9.11、Amazon Corretto 25.0.2。Spring Boot 4.2.0、Spring Framework 7.1.0、Spring Security 7.2.0、Tomcat 11.0.27、Thymeleaf 3.1.7.RELEASE、`ha-root` のJJWT 0.13.0を実際のMaven依存ツリーで確認した。
- Mavenリアクターで親POMと全7 Javaモジュールのランタイム依存ツリーをオフラインで取得した。外部依存164件のOSV一括照合は接続エラーで未完了。Apache TomcatとSpringの公式アドバイザリーを手動で確認した。全依存の照合と配布済み成果物の確認は今後の対応に含める。
- 初回調査では認証・JWT・ダッシュボード認証・共通APIキー照合・ログ関連の既存単体テスト9クラス30件が成功した。初回の調査結果は設定・呼び出し経路と既存テストの確認に基づく。稼働環境の過去ログ、デプロイ済みAWSリソース・公開範囲、およびブラウザー・DB結合テストは未確認。
- `springdocs` でSpring Security 7.2.0のリリースノートを確認した。リファレンスの取得は入力制約やHTTPリダイレクトで失敗したため、`context7` の現行資料で認可の方針を照合し、公式リファレンスの7.2.0表示を確認した。`context7` ではJJWT 0.13.0の署名とクレーム検証、Thymeleaf 3.1チュートリアルの出力エスケープも確認した。Thymeleafの3.1.7.RELEASE専用資料は未確認。`aws_documentation` ではAPI Gatewayのキーの用途、SSMパラメーターのアクセス制御、ALBのHTTPSリスナーを確認した。
