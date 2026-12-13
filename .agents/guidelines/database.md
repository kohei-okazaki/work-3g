# データベース

- DBのスキーマ変更はFlywayのマイグレーションファイルで管理すること。
- 適用済みのマイグレーションファイルを原則として変更しないこと。
- テストは本番環境と分離されたDBで実施すること。
- MySQLを利用する機能のテスト用DBには`ha-db`のFlywayマイグレーションを適用し、開発用Docker ComposeのMySQLとテーブル構成を揃えること。必要なデータはテスト用に作成し、テーブル不足を理由に検証対象のDBアクセスをモックに置き換えないこと。

## Mapperクラス
DBアクセスするMyBatisのMapperはControllerから直接利用を禁止とし、専用のパッケージからの利用のみとする。
 - 作成系の処理は「jp.co.ha.business.db.crud.create」
 - 検索系の処理は「jp.co.ha.business.db.crud.read」
 - 更新系の処理は「jp.co.ha.business.db.crud.update」
 - 削除系の処理は「jp.co.ha.business.db.crud.delete」
