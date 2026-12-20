# [Issue #1363 の受入確認](spec.md)

- [x] AC-01〜04　Flyway の履歴、Mapper・利用元、DB 資料、権限例、起動構成を調査し、[移行手順](plan.md)を整理する。
- [x] AC-01　全マイグレーションを適用した [新規構築テスト](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) と [V1.0.5 からの移行テスト](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/DashboardUserInfoMigrationTest.java) が成功した。
- [x] AC-02　ha-db の型・XML と ha-business、ha-dashboard、ha-root、ha-api、ha-batch の参照・テストを更新した。変更前と照合し、SQL ID 19 件、resultMap ID 4 件、業務処理と API 契約を維持した。
- [x] AC-03　全モジュールのクリーンビルド・品質検証、結合テスト、ブラウザー回帰が成功した。旧名称は用途と履歴を確認した。
- [x] AC-04　DB.xlsx の変更を物理名の共有文字列に限定した。生成 SQL と DDL・定義参照・削除用 SQL を照合し、変更した相対リンクを確認した。DB ツール 20 件、ha-docs 14 件が成功。静的生成後、Chromium で一覧の 12 列と 16 ページの処理図を確認した。

## 確認結果

- Testcontainers の MySQL 9.7.4 で新規構築後の Flyway validate、関連表の存在と Mapper の CRUD を確認した。V1.0.5 からの移行では有効行・削除済み行の全列、主キー・インデックスを含む表定義、健康目標との対応、回復世代が一致した。旧表はなく、新 Mapper で既存行の更新と次回 ID 100 の採番に成功した。validate 後の再適用は 0 件だった。
- JDK 25 で `bash ha-tools/scripts/verification/java.sh --all` を実行した。標準テスト 1,011 件と全モジュールの ArchUnit が成功し、JaCoCo の行・分岐の下限を満たした。Checkstyle は 0 件、SpotBugs は既知 105 件で新規 0 件だった。
- 旧クラス・旧 Mapper XML の残存は 7 モジュールの出力、JAR、アプリ内の DB ライブラリで 0 件だった。旧物理名は移行元の定義と検証、履歴、改名の説明で使用する。DB アカウント作成、テスト用のロールや不正入力、図のノード名は別の用途である。

## モジュール別の検証

行・分岐は標準の clean verify で出力した JaCoCo の値。結合は `:ha-api -am` に `-Dgroups=integration -Dha.mysql.integration=true` を指定した実行分で、ブラウザー検証は別集計とした。

| モジュール | 変更ファイル | 主な確認対象 | 標準 | 結合 | 行 | 分岐 |
| --- | ---: | --- | ---: | ---: | ---: | ---: |
| ha-common | 0 | 共通処理、依存関係 | 211 | 0 | 90.80% | 85.39% |
| ha-db | 15 | Flyway、Entity、Mapper、並び順、採番、削除 | 85 | 17 | 100% | 100% |
| ha-business | 28 | DI、利用判定、登録、更新、健康目標、回復、ロールバック | 271 | 11 | 89.71% | 93.01% |
| ha-api | 3 | 利用者のテストデータ、登録の正常・異常応答 | 45 | 2 | 100% | 100% |
| ha-dashboard | 13 | 認証、パスワード変更、計算画面、健康情報 | 182 | 0 | 97.43% | 87.01% |
| ha-root | 2 | 管理者の認証、一般利用者の検索と編集 | 150 | 0 | 97.20% | 84.13% |
| ha-batch | 9 | 日次抽出のページング、CSV 変換、健康情報取込、パージ | 67 | 0 | 91.03% | 87.38% |
| 合計 | 70 | 失敗・エラー・スキップはすべて 0 件 | 1,011 | 30 | | |

上記に ha-docs 47 ファイルと DB 規約 1 ファイルを加え、改名を 1 件として計 118 ファイル。

- Dashboard は `npm --prefix ha-dashboard run test:e2e:prebuilt` で Chromium・Firefox・WebKit の各 3 画面幅、各 13 シナリオの計 117 件が成功した。実際のフォーム認証と専用 MySQL を使い、回復サービスや外部送信等はテスト用の実装に置き換えている。回復処理の永続化は ha-business の結合テストで検証した。
- ブラウザー検証を起動する `DashboardPlaywrightIT` を JUnit 1 件として含めると、ha-dashboard は 183 件、全体は 1,042 件成功。管理画面はログイン・一覧編集の Vitest 38 件、API 応答を模擬した Chromium の E2E 3 件が成功した。
- 開発 DB と AWS に変更は加えていない。実環境の権限・配布・復旧は[リリース時の確認事項](plan.md)とした。
