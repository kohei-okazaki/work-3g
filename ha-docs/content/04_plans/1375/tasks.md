# 1375 検証記録

- [x] AC-02　権限の移行、キー発行、照合と一時キーの保護
- [x] AC-01・03　版固定、検索、基準値と換算、特殊値、MySQL
- [x] AC-02・03　一般 API と OpenAPI 契約の照合
- [x] AC-04　検索・詳細とブラウザー操作
- [x] 全体検証、設計と追跡表の更新

## 受入条件と確認箇所

| 確認対象 | 試験と確認内容 |
| --- | --- |
| AC-01 公開版 | [MySQL 結合](../../../../ha-business/src/test/java/jp/co/ha/business/component/FoodImportMySqlTest.java) で未取込、切替前後、廃止、旧版の履歴参照、分類を併用した検索、食品番号順、20件と21件の境界、末尾超過を確認する。全角英数字と連続空白は正規化し、% と _ はその文字として照合する。 |
| AC-02 許可 | [移行](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java) と [照合](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/DashboardUserInfoMigrationTest.java) で既存の運動許可を保ち、新しい許可を付与しないこと、一時キーへの許可禁止、認証世代の変更と失効を確認する。 |
| AC-02・03 API | [5操作の契約](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/FoodApiControllerTest.java) でヘッダー・利用者ID、認可、入力、版の照合順を確認する。実際の業務処理で 150 kcal/100 g を 150 g に換算し、基準値 150 と換算値 225、単位、微量・未測定を照合する。 |
| AC-03 換算 | [業務テスト](../../../../ha-business/src/test/java/jp/co/ha/business/food/service/FoodReferenceServiceTest.java) で 0.1〜9,999.9 g の両端、負数、ゼロ、桁超過、上限超過、未丸め値、推定値と各特殊値を確認する。 |
| AC-04 画面 | [Web テスト](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) で未認証、CSRF、初回公開前、該当なし、無効入力時の結果非表示を確認する。架空のうどんの生とゆでを区別し、ゆでの 95 kcal を 150 g に換算して 143 kcal と表示する。 |
| AC-04 ブラウザー | [Playwright](../../../../ha-dashboard/e2e/dashboard.spec.ts) でログイン、食品名・分類の併用、同名の調理状態の選択、150 g への変更、150 kcal と 225 kcal の比較、微量・未測定、出典と版、検索条件の復帰を確認する。 |

## 適用と利用

- [V1.0.12](../../../../ha-db/src/main/resources/db/migration/V1.0.12__nutrition_api_key.sql) を先に適用する。既発行の外部キーと一時キーに栄養操作を自動付与しない。栄養操作を使う本人が [キー管理画面](../../03_design/01_dashboard/設計書_1.4.2.健康情報APIキー管理画面.md) で明示して再発行する。以前の外部キーは失効する。
- Dashboard はログインしてメニューの「食品検索」を開く。初回の [食品成分表取込](../../03_design/03_batch/設計書_3.11.栄養情報JobSet.md) が公開に成功するまで未公開を案内する。版変更時は先頭から検索し直す。
- 確認には専用コンテナと架空の食品を使う。実環境の DB、AWS、外部検索サービスには接続しない。食事や目標の読書きは今回の許可画面・API の対象外。

## 結合・移行検証

- 専用 MySQL 9.7.4 を使用。Flyway の初回適用・再実行、外部キーと一時キーの既存行、DB 制約、パスワード変更と失効を確認した。DB 定義書は既存236行のセル値と書式を維持し、印刷範囲、フィルターと入力規則を1行延長した。
- `mvn -f ha-pom/pom.xml -pl :ha-api,:ha-root-api,:ha-batch -am test -P local -Dgroups=integration -Dha.mysql.integration=true` は終了コード 0。ha-db 24 件、ha-business 17 件、ha-root-api 7 件、ha-api 3 件、ha-batch 2 件の計53件が成功。スキップなし。
- 検索と並行取込の試験で異なる原表に同じ照合値を使っていたため、検索用の値を独立させた。公開前の案内は同一トランザクション内で公開済みのマスタを変更せず、未公開状態から確認した。
- 途中の実行で回復メールの送信待ちを取得できないケースが2件あった。回復処理・テストは変更せず、上記の全件と回復処理単独7件の両方で成功した。最初の失敗原因は特定できていない。

## Java とフロントエンドの確認

IDE のビルド出力と分けた同一ソースで `bash ha-tools/scripts/verification/java.sh --all` を実行した。全7モジュールのクリーンビルド、コンパイル、JUnit 1,260 件（ArchUnit 21 件を含む）、既存の JaCoCo 基準を通過。失敗・スキップなし。Checkstyle 0 件、SpotBugs 既知99件、新規0件。終了コード 0。

| モジュール | JUnit | うち ArchUnit | 行 | 分岐 | SpotBugs 既知 |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 227 | 2 | 90.77% | 85.79% | 8 |
| ha-db | 105 | 2 | 99.13% | 100.00% | 0 |
| ha-business | 336 | 3 | 90.63% | 95.96% | 24 |
| ha-root-api | 184 | 4 | 97.01% | 87.13% | 40 |
| ha-api | 68 | 5 | 100.00% | 100.00% | 0 |
| ha-dashboard | 245 | 4 | 97.72% | 89.33% | 1 |
| ha-batch | 95 | 1 | 93.98% | 91.68% | 26 |

- テストのメソッド順、名前、例外の説明を規約に合わせた。SpotBugs の指摘を受け、取得した分類・ページ・成分の一覧を固定し、値のない数値パラメーターを不正入力として扱った。再検査時の新規指摘はない。
- Dashboard の型検査、ESLint、Node テストと Vite ビルドが成功。依存宣言とロックに変更なし。npm audit は Critical、High、Moderate、Low、Info が各 0 件で終了コード 0。作業時のレポートは `target/final1375/target/verification/dashboard-audit.json`。未修正の例外なし。

## 設計資料の検証

要件、基本設計、詳細設計、機能一覧、追跡表、OpenAPI と DB 定義書を更新した。ha-docs は単体 43 件、静的生成 247 経路、出力確認 5 件がすべて成功した。変更した Markdown 103 ファイルの相対リンク 3,117 件と一般 API の externalDocs 14 件を照合し、参照先の欠落は 0 件だった。

## ブラウザー回帰試験

- 食品検索を追加したため、メニューのリンク数を10件から11件に更新し、食品検索の遷移先の検査を追加した。
- WebKit のスマートフォン幅で、CSV のエラー画面が返った直後に再選択するとエラーが消えない事象が再現した。ビルドした画面のモジュールを遅延させたテスト用ページでも、初期化前の選択ではエラーが残り、初期化後の選択では解消した。既存の入力検証、エラー非表示のアサーション、タイムアウトは維持し、テストで DOMContentLoaded を待って操作する。
- 表示モード試験では登録画面を再読み込みする直前にメール候補用の分割スクリプトの取得が中断され、WebKit のタブレット幅でページ例外が発生した。追加の反復試験で12回中1回再現した。再読み込み前に受信完了も検査するようにした。画面側の処理、ページ例外がないことの検査、すべての対象ブラウザーと画面幅を維持した。
- 受信完了の検査を加えた後の反復試験は12回連続成功。最終版で DashboardPlaywrightIT を実行し、Chromium・Firefox・WebKit と PC・タブレット・スマートフォン幅の9通りで各19件、計171件が成功した。終了コード 0。途中の WebKit で1件、実行時間 0 秒の失敗があったが、以降の全件試験で再現しなかった。
- PC は 1,440 × 900、タブレットは 820 × 1,180、スマートフォンは 390 × 844 のブラウザー設定を使用した。実機と本番環境では未実施。

確認時のローカルレポートは Java が `target/final1375`、結合が `target/ic1375` の各モジュールの `target` 配下、ブラウザーは `target/play1375/ha-dashboard/target/playwright.xml` にある。追加の反復試験を全件数に重複計上していない。
