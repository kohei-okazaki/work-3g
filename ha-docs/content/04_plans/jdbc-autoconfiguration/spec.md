# DB接続とトランザクションの自動構成

ha-api、ha-dashboard、ha-root、ha-batchが共有するDB接続とJDBCトランザクションの生成をSpring Bootに委ねる。接続先、認証情報の受け渡し、Flywayの実行制御、業務仕様、APIおよびDBスキーマは現行どおりとする。

| 受入条件 | 確認項目 |
| --- | --- |
| AC-01 | 両環境の設定からHikariCPが構成され、プールあたりの上限は8、最小アイドル数は0になる。 |
| AC-02 | 単一の自動構成DataSourceをMyBatisとJDBCトランザクションマネージャーが共有し、`transactionDefinition` の伝播・分離・読み取り専用設定を維持する。 |
| AC-03 | ユーザ登録の3件の書き込みが同時にコミットされ、2件目または3件目のDBエラーで先行書き込みもロールバックされる。宣言的トランザクションのコミット・ロールバックも検証する。 |
| AC-04 | Flywayが使用するDataSourceとBatchの履歴保存・ステップのトランザクションをDBで検証する。 |
| AC-05 | 4アプリのMaven検証とCheckstyle・SpotBugsを実施し、今回の変更に起因する違反がないことを確認する。 |
