# 1409 実施記録

- [x] AC-01　全モジュールの継承、Bean、文字列参照、AOP、テスト、設計の調査と[分類](plan.md)
- [x] AC-02　開発規約と配置、依存、例外契約の検査を更新
- [x] AC-01　共通層、CRUD、機能用、各アプリの順で本体・テストを移行
- [x] AC-03　現行資料を更新しリンクと参照を検査
- [x] AC-03　全体検証、結合テスト、ドキュメント検証

## 統合結果

| モジュール | 変更前の Service インターフェース数 | 統合件数 | 維持件数 | 削減ファイル数 |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 3 | 0 | 3 | 0 |
| ha-db | 0 | 0 | 0 | 0 |
| ha-business | 64 | 64 | 0 | 64 |
| ha-api | 4 | 3 | 1 | 3 |
| ha-dashboard | 18 | 18 | 0 | 18 |
| ha-root-api | 24 | 24 | 0 | 24 |
| ha-batch | 0 | 0 | 0 | 0 |
| 合計 | 113 | 109 | 4 | 109 |

[旧クラスと維持理由](plan.md#調査結果) · [解消した38パッケージ](plan.md#解消する実装パッケージ)

AC-01 では `ab0334986` の実装 115 件について改名、コメント、Override を除いた実装本体と移動先の対応、トランザクション指定 87 件の一致を確認した。共通契約の実装 6 件の改名、テストと補助クラスの移動は純減に含めない。

AC-02 では `CommonArchitectureTest` でファイル契約、`ApiArchitectureTest` で健康情報の共通契約と実装を限定する。一般 API、`DashboardArchitectureTest`、`RootArchitectureTest` は Controller が注入する具象型、`BusinessArchitectureTest` を含む 4 件は配置・命名・Bean 登録を検査する。

## 維持したインターフェース

| モジュール | インターフェース名 | 統合・改名後の実装クラス名 | 維持理由 |
| --- | --- | --- | --- |
| ha-common | CsvUploadService | HealthInfoCsvUploadService | 共通の読込と Dashboard の行変換を分けるモジュール間の契約。共通処理を default メソッドで提供する。 |
| ha-common | CsvDownloadService | HealthInfoCsvDownloadService、HealthInfoReferCsvDownloadService | 登録用と照会用の2実装を Bean 名で選択する。 |
| ha-common | ExcelDownloadService | HealthInfoExcelDownloadService、HealthInfoReferExcelDownloadService | 帳票ごとの2実装を Bean 名で選択する。 |
| ha-api | BaseAppApiService | HealthInfoRegistApiService、HealthInfoReferenceApiService | 登録と照会の2実装が検証と実行の契約を共有する。 |

Spring Security の UserDetailsService は外部の契約のため集計外。実装は Bean 名 authService を維持して AuthService に改名した。

## 更新した規約と資料

[Spring](../../../../.agents/guidelines/spring.md) · [命名](../../../../.agents/guidelines/glossary.md) · [Java レビューの参照先](../../../../.agents/skills/security-review/references/java-security.md) · [構成](../../../../ARCHITECTURE.md) · [検査](../../../verification.md) · [業務](../../../../ha-business/README.md) · [API](../../../../ha-api/README.md) · [Dashboard](../../../../ha-dashboard/README.md) · [要件の追跡](../../01_requirements/要件トレーサビリティ.md)

過去の記録は #1293、#1349、#1370 の移動先への相対リンクのみを更新した。特定コミットへのリンクは変更していない。次の詳細設計では現行の型と参照先を更新した。

- 00_共通仕様　[Springの依存性注入](../../03_design/00_共通仕様/Springの依存性注入.md)、[運動記録APIの共通仕様](../../03_design/00_共通仕様/運動記録APIの共通仕様.md)
- 01_dashboard　[1.0.ログイン機能](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md)、[1.1.健康情報登録機能](../../03_design/01_dashboard/設計書_1.1.健康情報登録機能.md)、[1.10.1.前回運動実績取得API](../../03_design/01_dashboard/設計書_1.10.1.前回運動実績取得API.md)、[1.10.2.独自種目追加API](../../03_design/01_dashboard/設計書_1.10.2.独自種目追加API.md)、[1.10.3.運動記録保存API](../../03_design/01_dashboard/設計書_1.10.3.運動記録保存API.md)、[1.10.運動記録と分析機能](../../03_design/01_dashboard/設計書_1.10.運動記録と分析機能.md)、[1.2.健康情報照会機能](../../03_design/01_dashboard/設計書_1.2.健康情報照会機能.md)、[1.3.健康情報一括登録機能](../../03_design/01_dashboard/設計書_1.3.健康情報一括登録機能.md)、[1.4.1.一般利用者設定変更・退会画面](../../03_design/01_dashboard/設計書_1.4.1.一般利用者設定変更・退会画面.md)、[1.4.2.健康情報APIキー管理画面](../../03_design/01_dashboard/設計書_1.4.2.健康情報APIキー管理画面.md)、[1.4.一般利用者登録・変更機能](../../03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md)、[1.5.カロリー計算機能](../../03_design/01_dashboard/設計書_1.5.カロリー計算機能.md)、[1.6.お知らせ一覧機能](../../03_design/01_dashboard/設計書_1.6.お知らせ一覧機能.md)、[1.7.1.回復メール送信処理](../../03_design/01_dashboard/設計書_1.7.1.回復メール送信処理.md)、[1.7.2.回復データの期限切れ削除処理](../../03_design/01_dashboard/設計書_1.7.2.回復データの期限切れ削除処理.md)、[1.7.パスワード再設定機能](../../03_design/01_dashboard/設計書_1.7.パスワード再設定機能.md)、[1.8.肺活量計算機能](../../03_design/01_dashboard/設計書_1.8.肺活量計算機能.md)、[1.9.問い合わせ機能](../../03_design/01_dashboard/設計書_1.9.問い合わせ機能.md)
- 02_api　[2.1.健康情報登録API](../../03_design/02_api/設計書_2.1.健康情報登録API.md)、[2.2.健康情報照会API](../../03_design/02_api/設計書_2.2.健康情報照会API.md)、[2.3.1.運動種目一覧取得API](../../03_design/02_api/設計書_2.3.1.運動種目一覧取得API.md)、[2.3.2.運動種目登録API](../../03_design/02_api/設計書_2.3.2.運動種目登録API.md)、[2.3.3.運動記録一覧取得API](../../03_design/02_api/設計書_2.3.3.運動記録一覧取得API.md)、[2.3.4.運動記録登録API](../../03_design/02_api/設計書_2.3.4.運動記録登録API.md)、[2.3.5.運動記録詳細取得API](../../03_design/02_api/設計書_2.3.5.運動記録詳細取得API.md)、[2.3.6.運動記録更新API](../../03_design/02_api/設計書_2.3.6.運動記録更新API.md)、[2.3.7.運動記録削除API](../../03_design/02_api/設計書_2.3.7.運動記録削除API.md)
- 03_batch　[3.0.健康情報登録バッチ](../../03_design/03_batch/設計書_3.0.健康情報登録バッチ.md)、[3.13.日次栄養情報データ分析連携バッチ](../../03_design/03_batch/設計書_3.13.日次栄養情報データ分析連携バッチ.md)、[3.4.AWS SQS取込バッチ](../../03_design/03_batch/設計書_3.4.AWS%20SQS取込バッチ.md)
- 04_calcapi　[4.3.カロリー計算API](../../03_design/04_calcapi/設計書_4.3.カロリー計算API.md)、[4.4.肺活量計算API](../../03_design/04_calcapi/設計書_4.4.肺活量計算API.md)
- 05_rootapi　[5.1.1.ログインAPI](../../03_design/05_rootapi/設計書_5.1.1.ログインAPI.md)、[5.1.3.セッション情報取得API](../../03_design/05_rootapi/設計書_5.1.3.セッション情報取得API.md)、[5.10.1.問い合わせ情報一覧取得API](../../03_design/05_rootapi/設計書_5.10.1.問い合わせ情報一覧取得API.md)、[5.10.2.問い合わせ情報編集API](../../03_design/05_rootapi/設計書_5.10.2.問い合わせ情報編集API.md)、[5.10.3.問い合わせ情報通知API](../../03_design/05_rootapi/設計書_5.10.3.問い合わせ情報通知API.md)、[5.11.バッチ実行履歴一覧取得API](../../03_design/05_rootapi/設計書_5.11.バッチ実行履歴一覧取得API.md)、[5.2.1.管理者サイトユーザ登録API](../../03_design/05_rootapi/設計書_5.2.1.管理者サイトユーザ登録API.md)、[5.2.2.管理者サイトユーザ編集API](../../03_design/05_rootapi/設計書_5.2.2.管理者サイトユーザ編集API.md)、[5.2.3.管理者サイトユーザ取得API](../../03_design/05_rootapi/設計書_5.2.3.管理者サイトユーザ取得API.md)、[5.3.1.一般利用者情報一覧取得API](../../03_design/05_rootapi/設計書_5.3.1.一般利用者情報一覧取得API.md)、[5.3.2.一般利用者情報編集API](../../03_design/05_rootapi/設計書_5.3.2.一般利用者情報編集API.md)、[5.4.API通信情報一覧取得API](../../03_design/05_rootapi/設計書_5.4.API通信情報一覧取得API.md)、[5.5.1.健康情報一覧取得API](../../03_design/05_rootapi/設計書_5.5.1.健康情報一覧取得API.md)、[5.5.2.健康情報編集API](../../03_design/05_rootapi/設計書_5.5.2.健康情報編集API.md)、[5.6.1.お知らせ情報一覧取得API](../../03_design/05_rootapi/設計書_5.6.1.お知らせ情報一覧取得API.md)、[5.6.2.お知らせ情報登録API](../../03_design/05_rootapi/設計書_5.6.2.お知らせ情報登録API.md)、[5.6.3.お知らせ情報編集API](../../03_design/05_rootapi/設計書_5.6.3.お知らせ情報編集API.md)、[5.6.4.お知らせ情報削除API](../../03_design/05_rootapi/設計書_5.6.4.お知らせ情報削除API.md)、[5.7.1.メモ情報一覧取得API](../../03_design/05_rootapi/設計書_5.7.1.メモ情報一覧取得API.md)、[5.7.2.メモ情報登録API](../../03_design/05_rootapi/設計書_5.7.2.メモ情報登録API.md)、[5.7.3.メモ情報編集API](../../03_design/05_rootapi/設計書_5.7.3.メモ情報編集API.md)、[5.7.4.メモ情報削除API](../../03_design/05_rootapi/設計書_5.7.4.メモ情報削除API.md)、[5.8.1.権限マスタ一覧取得API](../../03_design/05_rootapi/設計書_5.8.1.権限マスタ一覧取得API.md)、[5.8.2.問い合わせステータスマスタ一覧取得API](../../03_design/05_rootapi/設計書_5.8.2.問い合わせステータスマスタ一覧取得API.md)、[5.9.1.Top情報取得API](../../03_design/05_rootapi/設計書_5.9.1.Top情報取得API.md)、[5.9.2.Top情報健康情報取得API](../../03_design/05_rootapi/設計書_5.9.2.Top情報健康情報取得API.md)、[5.9.3.Top情報一般利用者情報取得API](../../03_design/05_rootapi/設計書_5.9.3.Top情報一般利用者情報取得API.md)、[5.9.4.運用指標取得API](../../03_design/05_rootapi/設計書_5.9.4.運用指標取得API.md)

## 検証結果

#1375 着手前のソースで検証。IDE の自動ビルドと干渉したため、同一のソースを別の作業ディレクトリにコピーしてクリーンビルドを行った。

- Java 標準検証（`java.sh --all`）は全7モジュール成功。JUnit 1,244 件（ArchUnit 21 件を含む）に失敗・スキップなし。Checkstyle 0 件、SpotBugs 既知 99 件、新規 0 件。JaCoCo の既存基準を全て通過（行 90.37〜100%、分岐 85.79〜100%）。
- MySQL・API 契約の結合 53 件、管理 API セッションのブラウザー検証、Dashboard の Playwright 162 件（3ブラウザー × 3画面幅）成功。
- ha-docs のテスト 43 件、静的生成、出力の検査 5 件と変更した参照先の確認に成功。

| モジュール | JUnit | うち ArchUnit | 行 | 分岐 | SpotBugs 既知 |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 227 | 2 | 90.77% | 85.79% | 8 |
| ha-db | 104 | 2 | 99.13% | 100.00% | 0 |
| ha-business | 328 | 3 | 90.37% | 95.74% | 24 |
| ha-root-api | 184 | 4 | 97.01% | 87.13% | 40 |
| ha-api | 63 | 5 | 100.00% | 100.00% | 0 |
| ha-dashboard | 243 | 4 | 97.85% | 88.56% | 1 |
| ha-batch | 95 | 1 | 93.98% | 91.68% | 26 |

集計の対象は #1409 の変更時点。#1375 で追加した画面・API・マスタの変更とテストは [別の検証記録](../1375/tasks.md) に分けた。
