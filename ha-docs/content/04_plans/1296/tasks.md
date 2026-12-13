# 作業と受入条件

- [x] 画面、業務層、Mapper、API の認可条件調査（AC-01〜03）
- [x] 設定と健康情報のバインド制限、本人確認（AC-01〜03）
- [x] 複数利用者テスト、設計書更新、品質確認（AC-04）

## 確認結果

| 条件 | 検証内容 |
| --- | --- |
| AC-01 | DashboardCsrfWebTest で別人のID・APIキー・有効期限を送信し、更新・削除の対象が本人であることを確認。UserTransactionTest でDBのAPIキーと有効期限の維持を検証。 |
| AC-02 | DashboardControllerTest で所有者が混在するCSVの保存を拒否。DashboardCsrfWebTest で保存・再取得・削除に同じキーを使用することを確認。HealthInfoRegistControllerTest で別人の登録応答をメール送信前に拒否。 |
| AC-03 | DashboardCsrfWebTest でセッションの利用者IDと認証本人の不一致によるログアウトと、MySQL上の本人・他人・存在しない健康情報の表示を検証。 |
| AC-04 | 設計1.0に画面・API別の所有者条件とメソッド認可の判断、設計1.4に再認証の検討結果を記載。 |

## 検証記録

- 修正前に設定IDの上書き、健康情報IDのバインド、セッション不整合の見逃し、登録応答の所有者不一致、CSV保存キーの不一致をテストで再現した。
- Java 25、Spring Boot 4.2.0 で `mvn -f ha-pom/pom.xml -pl :ha-business,:ha-dashboard,:ha-api -am verify -P local,ci-quality -Dha.mysql.integration=true` を実行。依存モジュールを含む456件が成功し、スキップは0件。テスト用MySQL 9.7.4にFlywayを適用した。
- Checkstyleは違反なし。既知指摘との比較で新規指摘なし。カバレッジ下限を満たした。一括登録フォームのリスト廃止で解消したSpotBugsの2件を既知指摘から削除した。
- ha-docsのテスト12件が成功。ブラウザーによる操作と実環境のS3・メール配信は未検証。
