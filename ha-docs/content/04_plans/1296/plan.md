# 実装計画

1. Dashboard の本人特定を認証 Principal に統一し、ログイン時に確認済み入力を破棄する。
2. フォームを許可リストで制限し、設定の更新項目を Dashboard と ha-business で明示する。
3. ha-db の所有者検索と ha-api のキー照合を確認する。API 契約・スキーマは維持する。
4. MockMvc、Flyway 適用済み MySQL、JUnit、Checkstyle、verify で検証する。切り替え時は再ログインする。
