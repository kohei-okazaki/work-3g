# #1301 検証記録

[受入条件](spec.md)と[切替手順](plan.md)を基に、次の順で検証する。

- [x] AC-01〜05 利用経路と設計を調査し、切替方針を確認する。
- [x] AC-02、03、05 V1.0.8とHealthApiKeyMapperの適用後に世代・期限・消費を確認する。
- [x] AC-01、02 Dashboardでの本人確認、管理一覧とログからの除外を確認する。
- [x] AC-03、04 業務層・API・Dashboard・Batchの認証と再利用の拒否を確認する。
- [x] AC-01〜05 要件・詳細設計・OpenAPI・DB資料を更新し、全体検証を終える。

| 受入条件 | 確認内容 | 主なテスト |
| --- | --- | --- |
| AC-01 | 認証本人・現在のパスワード・CSRF・多重送信防止、別IDを指定しても本人だけを操作 | DashboardCsrfWebTest、[ブラウザーテスト](../../../../ha-dashboard/e2e/dashboard.spec.ts) |
| AC-02 | 発行応答だけに平文を表示。ヘッダー・JSON・ログ・管理一覧に残さずDBにはダイジェストを保存 | BusinessComponentsTest、ApiLoggingTest、BaseAppApiControllerTest、RootReadApiTest、listEdits.test.mjs |
| AC-03 | 期限到達、所有者違い、再発行、失効、パスワード回復、削除後の復元で旧キーを拒否 | HealthApiKeyServiceImplTest、DashboardUserRecoveryPersistenceTest、DashboardUserInfoMigrationTest、DashboardCsrfWebTest |
| AC-04 | 単票・CSV・Batchで登録ごとに発行し、照会・再送を拒否 | HealthInfoWebTest、HealthInfoRegistrationServiceTest、HealthSubmissionServiceTest、HealthInfoFileRegistWriterTest、DashboardPlaywrightIT |
| AC-05 | 旧列と旧キーを移行せず、利用者と採番は維持。API契約を確認 | DashboardUserInfoMigrationTest、HealthInfoOpenApiIntegrationTest |

## 検証結果

CSV登録の画面テストは、ログイン情報の検索と一時キー発行を個別に設定し、他のテストが作成した利用者レコードに依存しないようにした。実際のキー発行・照合は専用MySQLを用いた画面テストとブラウザーテストで確認した。

- Javaは全7モジュールで計1,107件成功、スキップ0。CSVテストの修正後はDashboardと依存モジュールを再検証した。アーキテクチャテストとカバレッジ基準を通過し、静的解析に新規指摘はない。
- 専用MySQLを使ったDB・回復処理とOpenAPIの結合テストは31件成功。Flywayの検証済みバージョンを超えるMySQL 9.7.4の警告がある。実環境への適用は行っていない。
- DashboardはChromium・Firefox・WebKitで各3画面幅、各15シナリオの計135件成功。健康情報APIへの接続部分はテスト用に置き換え、実際の発行・照合・消費処理を通した。
- 管理画面はESLint・型検査と173件のテストに成功。設計書サイトは14件のテストと静的生成に成功。
- Dashboardのnpm auditは終了コード0。Critical・High・Moderate・Low・Infoはいずれも0件。
- 既存環境の切替、外部利用者のクライアント設定、HTTPSとプロキシのログ設定は[切替時の確認事項](plan.md)とする。
