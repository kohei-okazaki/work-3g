# ha-docs

[要件定義](content/01_requirements/README.md) · [基本設計](content/02_basic-design/README.md) · [詳細設計](content/03_design/機能一覧.md) · [要件トレーサビリティ](content/01_requirements/要件トレーサビリティ.md)

JavaアプリケーションのBean構成は [Springの依存性注入](./content/03_design/Springの依存性注入.md) を参照してください。

[品質検証の実行方法とレポート](verification.md)

[業務用語](content/01_requirements/00_system/用語集.md) と [命名規約](../.agents/guidelines/glossary.md) を参照してください。一般利用者のページは `dashboard-user` 配下に置き、既存の公開 URL はページのメタデータで指定します。

## DB定義・SQL

Java 側の変更は [DB 開発規約](../.agents/guidelines/database.md)、[Mapper の実装例](../ha-db/README.md#mybatis)、[JUnit と専用 MySQL の検証手順](../ha-db/coverage.md) を参照してください。

| 配置先 | 内容 |
| --- | --- |
| [db/DB.xlsx](./db/DB.xlsx) | テーブル定義とマスタデータの定義書。 |
| [db/ddl](./db/ddl/) | 定義書から生成するDDL。 |
| [db/dml](./db/dml/) | 定義書から生成するマスタデータ登録用DML。 |
| [db/others](./db/others/) | DB・ユーザの初期構築SQL、削除SQL、テーブル定義参照SQL。 |

SQL生成ツールは [ha-tools/db](../ha-tools/db/) で管理する。
Flywayが適用するマイグレーションSQLは [ha-db/src/main/resources/db/migration](../ha-db/src/main/resources/db/migration/) で管理し、`classpath:/db/migration`から読み込む。

## AWSローカル検証資料

| 配置先 | 内容 |
| --- | --- |
| [aws/local/step-functions](./content/aws/local/step-functions/) | 健康情報分析ワークフローの参考JSON。 |
| [aws/local/athena](./content/aws/local/athena/) | Athenaテーブルの作成・確認用の参考SQL。 |

これらはローカル検証・手動設定時の参考資料で、自動デプロイには使用しない。
現行環境のインフラ定義は [ha-infra/terraform](../ha-infra/terraform/) で管理しており、参考資料とは定義内容が異なる。
健康情報計算APIの実装・CloudFormation・デプロイ手順は [ha-calc-api](../ha-calc-api/README.md) を参照する。

## Build Setup

WSL2上にNode.js `^22.22.3 || ^24.15.0 || >=26.0.0` とnpmを用意し、`ha-docs` で実行します。
図の表示には ES2024 対応ブラウザ（Safari 17.4 以降など）を使用してください。

```bash
# 依存ライブラリのインストール
npm ci

# 図の描画と DB 変更手順のリンクの回帰テスト
npm test

# ローカルサーバ起動
npm run dev

# ビルド
npm run build

# ビルド済サーバ起動
npm run start

# 静的ファイル生成コマンド
npm run generate
```

開発サーバーは <http://localhost:8085> です。静的ファイルは `ha-docs/.output/public/` に生成されます。
