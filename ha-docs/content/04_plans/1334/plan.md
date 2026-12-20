# 入力経路の調査と実装方針

調査基点は #1333 適用後の `50ed0ee34`。対象は [Mapper 24件](https://github.com/kohei-okazaki/work-3g/tree/50ed0ee348de4c96c47782797f45f81060abd8a4/ha-db/src/main/java/jp/co/ha/db/mapper) と [XML 23件](https://github.com/kohei-okazaki/work-3g/tree/50ed0ee348de4c96c47782797f45f81060abd8a4/ha-db/src/main/resources/jp/co/ha/db/mapper)。[前回の基準値](../../../../ha-db/baseline-1345.md) から更新専用フラグメントがなくなり、今回の変更前は103か所で文字列を展開していた。

| 変更前 | 箇所 | 入力経路と対応 |
| --- | ---: | --- |
| `${limit}` | 4 | ApiLog、HealthInfo、NewsInfo、RootUserNoteInfo の selectByExample。現在は主に健康情報の検索で固定の整数または SelectOption の上限を渡す。4件とも `#{limit}` に変更。 |
| `${orderByClause}` | 35 | 単表16件の通常検索と RowBounds 検索、結合検索3件。[SelectOption](https://github.com/kohei-okazaki/work-3g/blob/50ed0ee348de4c96c47782797f45f81060abd8a4/ha-common/src/main/java/jp/co/ha/common/db/SelectOption.java) の列名と SortType、または健康情報の固定順を [検索サービス](https://github.com/kohei-okazaki/work-3g/tree/50ed0ee348de4c96c47782797f45f81060abd8a4/ha-business/src/main/java/jp/co/ha/business/db/crud/read/impl) が Example に設定する。各 XML が検証に使うテーブルを固定する。 |
| `${criterion.condition}` | 64 | 16表の Example_Where_Clause 内の値なし・単一値・範囲・リストの4分岐。各 Example の addCriterion は列と演算子をリテラルで組み立てる。XML で条件ごとに検証し、検証済みの conditionSql を展開する。 |

管理画面や Dashboard の呼び出し元では列名をコードで指定し、ページ番号などの入力はページ条件へ渡す。調査範囲で外部入力をそのまま SQL 式にする呼び出しは確認されなかった。一方、Example の setter は文字列を受け取れるため、Mapper 直接呼び出しも含めて SQL 生成時に制限する。

バインド変数では識別子・演算子・方向を表現できないため、当時の `ExampleSql`（[#1338](../1338/plan.md) で並び順の検証を SortColumns に移行） を経由する条件式64か所と並び順35か所に文字列展開を限定する。列追加時は対象表の許可リストを照合する。既存の固定順と固定件数、Batch の読取位置・件数、ジョブ検索の offset・pageSize のバインドは維持する。

アノテーションは DataPurgeMapper の DeleteProvider 1件。tableKey を USER または API_LOG に対応付け、対象外のキーを拒否し、更新日時をバインドするため変更しない。データ移行は不要。切り戻し時は XML と Java の検証処理を同時に戻す。
