# ha-dashboard

## 概要
健康管理アプリのダッシュボードを管理するプロジェクト

## フロントエンドの開発

Node.js 24.15.0（[.nvmrc](.nvmrc)）と npm 11.12.1 を使います。以下のコマンドはリポジトリルートで実行します。依存関係は [package-lock.json](package-lock.json) で固定します。

```bash
npm --prefix ha-dashboard ci
npm --prefix ha-dashboard run dev
npm --prefix ha-dashboard run watch
```

`dev` は開発用に1回ビルドします。`watch` は初回ビルド後も変更を監視します。どちらも `target/generated-resources/dashboard/` に出力します。ビルドが終わったら Spring Boot の [ログイン画面](http://localhost:8080/login) を再読み込みします。

### Compose で起動する

[ローカル環境の準備](../ha-build/README.md#wsl2での起動) に従って `.env` を設定します。初回と Dockerfile 変更時は開発用イメージをビルドします。

```bash
docker compose --project-directory . -f ha-build/docker/docker-compose.yml build ha-dashboard
docker compose --project-directory . -f ha-build/docker/docker-compose.yml up -d ha-dashboard
```

起動時にコンテナの Maven が資材を生成します。起動後にホストで `npm --prefix ha-dashboard ci` と `npm --prefix ha-dashboard run watch` を実行すると、bind mount を通じて変更が反映されます。コンテナの `node_modules` は専用ボリュームに配置します。

### Maven から起動する

JDK 25、Maven 3.9 と [ローカル接続設定](../ha-build/README.md#mavenでのビルド) を用意します。ホスト側の `watch` の初回ビルド後、別の端末で次を実行します。

```bash
mvn -f ha-pom/pom.xml -pl :ha-business -am -Dmaven.test.skip=true install
mvn -f ha-dashboard/pom.xml -Ddashboard.assets.prebuilt=true spring-boot:run
```

`dashboard.assets.prebuilt=true` は作成済みの資材を使う指定です。`spring-boot:run` は監視中の生成先をクラスパスの先頭に追加します。`clean` は生成先を削除するため、通常のパッケージ作成では監視を終了し、次のコマンドで依存の導入から実行します。

```bash
mvn -f ha-pom/pom.xml -pl :ha-dashboard -am clean package
java -jar ha-dashboard/target/dashbaord-1.0.0.jar
```

### 編集元と配信

- [frontend/entries/common.ts](frontend/entries/common.ts) が現行レイアウトの共通入口です。既存の `forms.js` と [frontend/styles/common.css](frontend/styles/common.css) 経由の `mobile.css` を束ねます。再利用する DOM 処理は `frontend/components/` に置きます。
- 画面専用の処理は `frontend/entries/<画面名>.ts` に置き、[vite.config.ts](vite.config.ts) の `entries` に追加します。対象画面から `th:replace="~{layout/assets :: 画面名}"` で対応するフラグメントを読み込みます。
- Vite は `META-INF/dashboard/manifest.json` の入口と静的 import から、ハッシュ付き JS・CSS を参照する `templates/layout/assets.html` を生成します。[共通レイアウト](src/main/resources/templates/layout/template.html) の `common` フラグメントは Thymeleaf の URL 式でコンテキストパスを補い、同一オリジンの `/static/assets/` を参照します。
- `npm --prefix ha-dashboard run build` は `typecheck`、`lint`、`test`、本番用の最小化ビルドを順に実行します。依存の監査は `npm --prefix ha-dashboard run audit`、Java を含む検証は [品質検証手順](../ha-docs/verification.md) を参照してください。

## 画面一覧

- ログイン画面
- アカウント作成画面
- アカウント設定変更画面
- パスワード再設定画面
- 健康情報登録画面
- 健康情報一括登録画面
- 健康情報照会画面
- 健康情報詳細画面
- 肺活量計算画面
- カロリー計算画面
- お知らせ画面

## ログ
- 文字コード：UTF-8
- 配置先：
    - local環境：/var/app/log/
    - dev環境：/var/app/log/
    - ファイル名：dashboard-${log_level}.log
