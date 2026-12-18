# MySQL・MyBatis・Flyway

`ha-business` の呼び出し元や Batch の `queryId` から [Mapper](../../../../ha-db/src/main/java/jp/co/ha/db/mapper/) と [同名 XML](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/) をたどる。[DB 規約](../../../guidelines/database.md) と照合し、検索条件・取得専用 DTO、対象に応じて SQL アノテーション、Provider、バッチ JDBC も確認する。MySQL のサーバー版は Compose／対象環境の定義、Connector/J と Flyway は POM・BOM から確認する。

- MyBatis の `#{...}` によるバインドと `${...}` の文字列置換を見分ける。リテラル値と識別子を区別し、動的なテーブル名・列名・並び順はサーバー側の固定値への対応付けを確認する。XML だけでなく Java 側の SQL 連結や文字列として受け渡す条件も追う。
- 主キーの検索・更新・削除、ページング、一括操作、動的な `WHERE` の空条件で、主体に対応する所有者条件や管理者権限が維持されるか確認する。対象レコードの選択、更新、影響行数の扱い、トランザクション境界を照合する。回復トークンの消費やセッション失効の関連更新では並行実行時の整合性を確認する。
- アプリ、移行、管理用の DB ユーザーが必要とする権限と、TLS・証明書検証を環境ごとに確認する。取得列、エラーログ、スロークエリーログ、バックアップ、開発用サンプルへの個人情報・健康情報の複製を調べる。
- `ha-db/src/main/resources/db/migration/` の Flyway SQL で、既定・初期データに含まれる認証情報、権限変更、既存行の所有者や公開範囲、バックフィルと制約の適用順を確認する。設計資料と実際に実行される SQL の対応を追う。

公式資料は [MyBatis SQL Map XML](https://mybatis.org/mybatis-3/sqlmap-xml.html)、[MySQL 9.7 Security](https://dev.mysql.com/doc/refman/9.7/en/security.html)を参照する。環境の MySQL 系列と Connector/J の版は個別に確認する。
