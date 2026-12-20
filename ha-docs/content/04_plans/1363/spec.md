# 一般ユーザ管理テーブルの改名

[Issue #1363](https://github.com/kohei-okazaki/work-3g/issues/1363) に従い、Dashboard の一般利用者と管理者の保存先を区別し、テーブルと Java の型を対応付ける。

| 受入条件 | 確認内容 |
| --- | --- |
| AC-01 | 新規構築でも V1.0.5 からの更新でも、一般利用者のテーブルは `DASHBOARD_USER_INFO` のみ。列、主キー、採番、既存行、関連行と過去の Flyway 履歴を維持する。 |
| AC-02 | `DashboardUserInfo` と `DashboardUserInfoMapper`、同名 XML を全利用先で使用し、登録・検索・更新・削除と Batch の抽出条件を維持する。 |
| AC-03 | 認証、アカウント回復、健康情報、管理機能、バッチの既存テストと品質基準を満たし、旧クラスと旧 XML が成果物に残らない。 |
| AC-04 | DB 定義、現行設計、[DB 規約](../../../../.agents/guidelines/database.md) を整合させ、[停止・移行・復旧手順](plan.md)を用意する。 |

`SEQ_USER_ID`、関連テーブル、Service、DTO、API 契約、画面、パージ指定の `user`、CSV と S3 のキーは維持する。実環境への反映は対象外とする。
