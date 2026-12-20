# #1298 対応状況

- [x] 現行の登録・設定・回復・管理経路、認証処理と保存列の確認
- [x] AC-01・02 共通入力判定、保存形式、旧形式照合と境界テスト
- [x] AC-03・04 Dashboard の本人確認、確認用セッション、再表示とログの保護
- [x] AC-01・03・04 管理画面、管理APIと OpenAPI の変更
- [x] AC-05 初期期限と既存期限の回帰確認
- [x] 要件・基本設計・詳細設計・OpenAPI の更新
- [x] 標準品質検証と結合試験

## 受入条件ごとの確認

| 対象 | 主な確認先 |
| --- | --- |
| AC-01 | PasswordPolicyTest で14・15・16・64・71・72・73文字、補助文字、連番、繰り返し、既知の漏えい値、制御文字、不正なUTF-16を検証。 |
| AC-02 | PasswordConfigTest で新旧の照合、ランダムなソルト、長い入力の末尾差異と bcrypt の72バイト超過を検証。新方式の実装前に2件の失敗を確認。 |
| AC-03 | UserPasswordTest、UserTransactionTest、RootPasswordIntegrationTest で本人確認、確認結果の使い回し拒否、権限と更新の原子性を検証。回復の再検証・トークン消費は AccountRecoveryPersistenceTest で確認。 |
| AC-04 | DashboardCsrfWebTest、UserRecoveryWebTest、RootApiAspectTest で確認時のセッション、入力不正時の画面とログを検証。管理画面は送信後に認証情報を破棄する。 |
| AC-05 | UserAccountServiceImplTest と RootPasswordIntegrationTest で初期期限、UserTransactionTest と LoginCheckTest で既存期限の維持と期限切れ拒否を検証。 |

## 検証記録

- Java 全7モジュールで1,014件成功、失敗・スキップ0件。配置・依存検査を含む。Checkstyle、SpotBugs の新規指摘は0件、JaCoCo は全モジュールで下限を満たした。業務層の分岐は304/318（95.60%）。
- Dashboard は npm audit、型検査、lint、Node テスト、Vite ビルドを通過。Chromium、Firefox、WebKit と3画面幅の組み合わせで117件成功。
- 通常の出力先で Maven clean が失敗したため、作業ツリーと変更対象の内容が一致する検証用コピーで java.sh --all を実行した。MySQL と Dashboard のブラウザー試験もビルド出力を分離した。

- 管理画面の lint、型検査、Vitest 151件、Chromium 3件が成功。
- 専用 MySQL で MySqlPersistenceIntegrationTest 4件と AccountRecoveryPersistenceTest 7件が成功。
- 管理者向け OpenAPI 3.1.0 の構文と長さ・条件付き必須定義を検査。変更文書内の相対リンク1,083件で参照先の欠落なし。
