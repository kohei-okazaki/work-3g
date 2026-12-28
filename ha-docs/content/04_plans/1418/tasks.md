# #1418 実装・検証記録

[計画](plan.md)に沿って依存順に実施する。

- [x] 1 旧 DDL、MyBatis、画面・API・分析側と起動定義を調査
- [x] 2 AC-01 Flyway で過去の食事と登録名を補完し照合
- [x] 3〜4 AC-02・03 MealService、NutritionService と Mapper を移行
- [x] 5〜6 AC-04 マスタの制約変更と FoodImportService の原子性を確認
- [x] 7 AC-03・06 外部契約、Dashboard、認可と再確認を確認
- [x] 8 AC-05 日次出力から nutrition.py までを検証
- [x] 9 旧クラス・SQL と依存の残存を検索
- [x] 10 AC-06 結合・品質検証と資料・画面差分を確認

## 専用環境での照合

- MySQL 9.7.4 の空 DB と V1.0.16 までのデータで [V1.0.17](../../../../ha-db/src/main/resources/db/migration/V1.0.17__meal_snapshot.sql) を検証。公開中と過去の両方に同じ番号を置き、過去の基準値・出典、論理削除、摂取量とお気に入り名を照合した。
- [取込と出力の結合試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java)で原本なし、不正、同一内容、取込競合、ロールバック、出力中の洗い替えと並行再送を確認。[食事の結合試験](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java)で日週月の集計、所有者、廃止、再編集・再利用を確認した。
- 文科省の2026年3月27日訂正分を模擬 S3 から配布用 JAR で取得し、[API の通し試験](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/NutritionWorkflowIT.java) と [圧縮 CSV の Python 読取り](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportOriginalIT.java)を実施した。
- Dashboard は専用 DB から162枚を取得。食品検索から栄養集計までの 1.13.1〜5 の PC・スマートフォン画像38枚を反映し、再比較で一致した。

## 回帰検証

- Java は自動ビルドとの競合を避けて同じソースを隔離し、`local,ci-quality` で全体を検査した。API の分岐不足を解消し、任意の本文を扱う契約検査を直して API と依存先を再検証した。最終結果は7モジュール計1,332件で失敗・エラー・スキップ0件。Checkstyle・SpotBugs の新規指摘0件、JaCoCo 基準達成。API は107分岐をすべて実行した。
- 取込・移行・食事・API・画面・出力の対象試験102件が成功。原本試験では子プロセスが標準出力を継承するため、Surefire が Spring の起動表示を通信路への直接出力として警告した。JAR の終了値・DB・圧縮ファイルを個別に検証した。
- HA Docs の通常試験60件、静的生成、生成物試験6件が成功。開発サーバーと生成サイトで幅1,366 px と390 px を使い、対象5ページの画像38枚の読込みと表示領域を確認した。
- 分析用 Python 11件、JobSet の起動試験6件、DB 定義・DML ツール21件が成功。分析用の実装と試験は Ruff の検査と書式確認も成功した。
- Terraform は定義変更なし。書式検査、dev の validate、モック試験11件と食品連携の検査を実施し、日付指定・ECS の起動引数・S3 権限・失敗監視を確認した。
- Dashboard の npm audit は全重要度で0件、終了コード0。ローカルの検査結果は `target/1418-dashboard-audit.json` に出力した。
- Flyway は検証済みの MySQL が9.4までという警告を出した。プロジェクト指定の9.7.4で移行を確認した。運用前には退避 DB でも照合する。

## 処理時間とロックの観測

開発 DB から隔離した Compose プロジェクトで、MySQL 9.7.4 のデータ領域を一時メモリ上に置いた。ループバックの模擬 S3 とローカルプロファイルの JAR を使った。各条件1回の参考値で、運用環境の処理時間や上限を保証しない。

| 原本 | 履歴の開始から終了 | Java 起動を含む全体 | 登録食品 | 成分明細 |
| --- | ---: | ---: | ---: | ---: |
| 初回 | 10.86 秒 | 27.71 秒 | 2,538 | 134,514 |
| 同じ原本を再取込 | 17.84 秒 | 31.77 秒 | 2,538 | 134,514 |

再取込の起動から終了まで、別接続から単一 SELECT で4表の件数と `performance_schema.data_lock_waits` を55回確認した。食品群18、食品2,538、成分53、明細134,514が全回一致し、観測時の待機は0件。Docker 経由の接続・集計込みで中央値319 ms、最大1,518 ms。標本間の短い待機は検出できない。同一件数での内容の切替は合成原表を使う結合試験で別に確認した。

AWS への反映、運用 DB の移行、外部クライアントの配布は行っていない。[移行・復旧手順](../../../food-import.md#データ移行と切替)に沿い、停止期間と復元方法を確認してから切り替える。
