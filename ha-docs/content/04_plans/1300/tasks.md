# 対応と検証

- [x] #1300 の要件、既存の認証・回復処理、承認済み方針を確認
- [x] AC-01、02 DashboardAuthInfo、認証プロバイダー、設定、インターセプターと境界テスト
- [x] AC-03、04 DashboardUserInfoMapper、ログイン世代照合、設定・回復処理と MySQL、MockMvc の回帰テスト
- [x] AC-05 要件・詳細設計と ECS 運用方針の整合
- [x] AC-01〜04 Java 全体の品質検証、専用 MySQL、ブラウザー回帰

## 検証記録

- 変更前の専用 MySQL でメール変更後も世代が 0 のままとなることを再現した。変更後は同一メールの再保存、メール変更、パスワード変更、退会を [MapperMySqlTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) で確認した。[DashboardUserTransactionTest](../../../../ha-business/src/test/java/jp/co/ha/business/component/DashboardUserTransactionTest.java) は関連テーブルの更新失敗時に世代も戻ることを検証する。
- [認証テスト](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/login/auth/DashboardAuthenticationTest.java) は直列化する属性、期限直前・期限到達時・旧セッションと認証破棄を検証する。[画面テスト](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) は認証前後のID、確定後のセッション破棄、DB照合障害を確認した。
- Java 全7モジュールの標準検証（java.sh --all）は1,018件成功、失敗・スキップなし。Checkstyle の指摘と SpotBugs の新規指摘は0件。Dashboard の JaCoCo は行97.60%、分岐87.31%。最終差分に対し、認証・画面・DB 関連115件と Checkstyle を再実行し成功した。専用 MySQL は Mapper 16件、永続化4件、回復7件が成功した。
- 通常の画面テストと Playwright を同じテスト JVM で続けて実行すると、登録データが固定IDのテストと衝突した。標準手順どおり実行を分け、HealthInfoWebTest 25件の成功と組み込みサーバーの無操作期限、ログイン前後のCookieの変更を確認した。
- Playwright は Chromium・Firefox・WebKit と3画面幅の全117件が成功した。同時ログイン後の別セッションの失効、再ログイン、回復完了を全9構成で確認した。
- ha-docs のテスト14件が成功し、更新した詳細設計書の Mermaid 図18件をブラウザーで描画確認した。設計は[ログイン機能](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md)と[設定変更](../../03_design/01_dashboard/設計書_1.4.アカウント登録・変更機能.md)を参照する。

## 環境での確認事項

無操作30分はサーバーへの設定反映、絶対期限8時間は時刻を指定した境界値テストで確認した。実時間経過の試験と AWS 上の HTTPS・ALB・複数タスクでの動作確認は行っていない。dev の展開前にブラウザーから HTTPS で利用できることを確認する。複数タスク化する際はログイン機能の設計に従い、振り分けと障害時の再ログイン方針を検証する。
