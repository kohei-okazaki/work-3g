# ha-docs

[要件定義](content/01_requirements/README.md) · [基本設計](content/02_basic-design/README.md) · [詳細設計](content/03_design/機能一覧.md) · [要件トレーサビリティ](content/01_requirements/要件トレーサビリティ.md)

JavaアプリケーションのBean構成は [Springの依存性注入](./content/03_design/Springの依存性注入.md) を参照してください。

[品質検証の実行方法とレポート](verification.md)

## HA Docs の使い方

TOP の検索欄または文書ヘッダーの検索から、ページ名・カテゴリ・パスを検索できます。Ctrl+K（macOS では ⌘K）で検索を開き、上下キーと Enter で移動します。空白区切りで絞り込み、Esc で閉じます。Markdown 本文は検索対象外です。

左のメニューではカテゴリ名から一覧を開き、矢印で子ページを表示します。960px 未満ではヘッダーからメニューを開きます。目次は本文の H2・H3 に連動し、1280px 未満ではページタイトルの下から展開できます。初期テーマは OS に従います。手動で選んだ設定をブラウザの `ha-docs.theme` に保存します。

### 文書を追加するとき

- ページを `pages/` に置き、[ナビゲーション](lib/navigation.mjs) に公開パスとタイトルを登録します。パンくず、H1、メニュー、前後のページ、検索がこの定義を共有します。本文には H2 から見出しを付けます。
- 詳細画面のレイアウトは [AppNavigationLayout](components/AppNavigationLayout.vue)、配色は [Vuetify テーマ](nuxt.config.ts)、本文の共通スタイルは [baseLayout.css](assets/baseLayout.css) で管理します。
- 静的サイトでは `ssr: false` を維持します。配信時は生成したルート別の `index.html` と共通アセットをまとめて配置します。GitHub の資料は対象ブランチを参照するので、ブランチの移行時にリンク先も確認します。
- Phase 2 ではナビゲーションと検索のデータ源、[見出しの抽出](composables/usePageHeadings.js)を Nuxt Content に置き換えられます。目次は `id`、`title`、`level` を受け取ります。[受入条件](content/04_plans/1391/spec.md) · [検証記録](content/04_plans/1391/tasks.md)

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

# ナビゲーション・検索・目次・テーマ、図の描画、DB 定義とリンクの回帰テスト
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
