# Issue #1294 Springプロファイル設定

Java 4アプリのDB・システム・AWS設定をSpring BootのYAMLで管理し、DBパスワードは環境から注入する。対象は既存の `local` と `dev` とする。

- AC-01 各アプリが共通YAMLと該当プロファイルのYAMLを読み込み、従来のHikariCP、システム、AWS設定を取得できる。
- AC-02 ローカルComposeが `.env` の認証情報をJavaサービスとMySQLへ渡す。必須の認証情報が空の場合はCompose構成の解決が失敗する。
- AC-03 devのECSタスク定義が既存のParameter StoreのSecureStringを `SPRING_DATASOURCE_PASSWORD` に注入する。
