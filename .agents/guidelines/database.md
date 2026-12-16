# データベース

- DB構造の正は `ha-db/src/main/resources/db/migration/` のFlyway DDLとする。スキーマ変更は新しいマイグレーションで管理する。
- 適用済みのマイグレーションファイルを原則として変更しないこと。
- テストは本番環境と分離されたDBで実施すること。
- MySQLを利用する機能のテスト用DBには`ha-db`のFlywayマイグレーションを適用し、開発用Docker ComposeのMySQLとテーブル構成を揃えること。必要なデータはテスト用に作成し、テーブル不足を理由に検証対象のDBアクセスをモックに置き換えないこと。

## Mapper の配置基準

- Codex で作成・変更する前に、対象テーブルの Entity、Key、Example、Mapper と同名の Mapper XML を確認する。既存の型と SQL を直接修正し、同じ責務を持つ類似クラスを新設しない。
- 単一テーブルの CRUD、検索、ページング、集計は `jp.co.ha.db.mapper` のテーブル別 Mapper に置く。XML の namespace はインターフェースの完全修飾名、SQL ID はメソッド名と一致させる。Batch の queryId とテストも確認する。
- `mapper.custom` には複数テーブルの結合や横断処理、フレームワーク管理テーブルの操作、認証・回復処理など独立した責務を置く。新設時はテーブル別 Mapper から分ける理由をクラスの Javadoc に記載する。

## Mapper の呼び出し
DBアクセスするMyBatisのMapperはControllerから直接利用を禁止とし、ha-businessモジュールの専用のパッケージからの利用のみとする。
 - 作成系の処理は「jp.co.ha.business.db.crud.create」
 - 検索系の処理は「jp.co.ha.business.db.crud.read」
 - 更新系の処理は「jp.co.ha.business.db.crud.update」
 - 削除系の処理は「jp.co.ha.business.db.crud.delete」
