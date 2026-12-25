# #1285 実装計画

1. [ログイン API](../../03_design/05_rootapi/設計書_5.1.1.ログインAPI.md) は AuthServiceImpl で管理者情報を取得し、認証マネージャーが PasswordEncoder で照合する。JWTAuthenticationFilter はログイン成功時に JwtEncoder を使って発行する。
2. Boot 4.2.0 の `spring-boot-starter-security-oauth2-resource-server` を使用する。JJWT 0.13.0 の鍵長による HMAC 選択を保持し、SSM の同じ鍵を発行と検証に使用する。JWTAuthorizationFilter と JJWT 依存を削除する。
3. JwtDecoder で署名と時刻、管理者 ID を検証する。JwtAuthenticationConverter の既定のスコープ変換は使わず、文字列の主体と空の権限を維持する。既存テストの 403 に合わせ、従来は解析例外が伝播していた不正 JWT も認証拒否として処理する。
4. MockMvc、Flyway 適用済み MySQL、管理画面のテストと Java 品質検証を実行する。DB・AWS の変更はなく、切り戻しは旧アプリへの差し戻しで行う。

## 互換性の確認

- [Spring Security 7.2 の Resource Server](https://docs.spring.io/spring-security/reference/7.2/servlet/oauth2/resource-server/jwt.html) とプロジェクトの 7.2.0 の実装を照合した。既定のクレーム変換が発行時刻を補う前に `iat` の有無を確認する。
- 発行・検証には UTC の絶対時刻を使用する。サーバーのタイムゾーンに影響されず、発行時刻から 8 時間で失効する。旧環境で未来の発行時刻を持つ JWT が生成されていた場合は再ログインが必要になる。
- 業務ロールの強制や発行済み JWT の即時失効は [SEC-02、SEC-08](../java-security-review/spec.md) で別途扱う。
