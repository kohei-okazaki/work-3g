# ha-dashboard

dev の公開入口は [共有 ALB](../ha-infra/terraform/README.md#共有-alb-の切り替え)から HTTP 80、監視は `/healthz` です。停止前にリンク付き通知を止め、再開後は正規 HTTPS URL、Cookie と再ログインを確認します。local は HTTP 8080 を使います。

## 概要
健康管理アプリのダッシュボードを管理するプロジェクトです。ログイン前後ともヘッダーの月ボタンでダークモードに切り替え、太陽ボタンでライトモードに戻せます。[表示モード](UI.md#表示モード)は同じタブで保持し、新しいセッションではライトモードで開きます。

## 実装とテストの入口

[Amazon Bedrock のローカル設定](../ha-tools/bedrock/README.md)は Batch と共通です。local はスタブで起動し、[起動試験](src/test/java/jp/co/ha/dashboard/ApplicationStartupTest.java)もスタブを使います。

[AI健康分析](src/main/java/jp/co/ha/dashboard/aihealth/)は TOP または機能メニューから開きます。`/ai-health/settings` で利用に同意し、`/ai-health` で週間・月間を選び、実行を確認すると本人の記録を分析できます。TOP と `/ai-health/history` には保存済みの結果を表示します。サンプルは外部に送信せず、実通信の履歴と分けます。[画面設計](../ha-docs/content/03_design/機能一覧.md#ai健康分析の画面)と[画面用 Service の試験](src/test/java/jp/co/ha/dashboard/aihealth/service/AiHealthDashboardServiceTest.java)を参照してください。定期分析は利用設定で有効にした人が対象です。[週・月別の起動手順](../ha-batch/README.md#週間月間ai健康分析)を参照してください。

[画面の機能別パッケージ](src/main/java/jp/co/ha/dashboard/) でフォーム、Controller、画面用 Service を確認する。認証主体は `security`、ログイン処理は `login.auth`、健康情報の入出力は `healthinfo.service` にある。

利用者登録と設定変更では [UserRegistService](src/main/java/jp/co/ha/dashboard/user/service/UserRegistService.java) と [UserSettingService](src/main/java/jp/co/ha/dashboard/user/service/UserSettingService.java) がそれぞれフォームを変換し、登録は `DashboardUserRegistrationService` でメール本人確認を済ませた後に、設定変更は現在のパスワードを確認した後に `DashboardUserService` で書き込む。

配置と依存の検査は [DashboardArchitectureTest](src/test/java/jp/co/ha/dashboard/DashboardArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

ログイン後のユーザ設定から「健康情報APIキーの管理」を開き、現在のパスワードで本人確認して発行または失効します。新しいキーは一度だけ表示します。[90日の期限と失効条件](../ha-docs/content/02_basic-design/02_api/健康情報API.md)を参照してください。

「食品検索」から [食品の検索](src/main/resources/templates/food/search.html) と [指定重量での換算](src/main/resources/templates/food/detail.html) を利用できます。[食品成分表の取込](../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md)で更新した食品を使います。選択後に内容が変われば再確認し、保存済み明細の重量変更は登録時の基準値から換算します。[画面の処理](src/main/java/jp/co/ha/dashboard/food/)と一般 API は [食品の共通処理](../ha-business/src/main/java/jp/co/ha/business/food/service/FoodReferenceService.java) を共有します。外部アプリで使うときはキー発行時に栄養操作を許可してください。

「食事履歴」から[登録・編集](src/main/resources/templates/meal/input.html)と[履歴の確認・再利用・削除](src/main/resources/templates/meal/history.html)へ進めます。入力中の内容はセッションに保持します。新規選択は現在の食品、編集時の重量変更は登録時の基準値で換算します。[下書きと再確認のテスト](src/test/java/jp/co/ha/dashboard/food/service/MealDashboardServiceTest.java) ・ [画面と CSRF のテスト](src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java)

「栄養管理」から[日・週・月の比較](src/main/resources/templates/nutrition/index.html)と[摂取目標の設定](src/main/resources/templates/nutrition/goals.html)を開けます。[画面処理](src/main/java/jp/co/ha/dashboard/food/service/NutritionDashboardService.java)は一般 API と同じ [NutritionService](../ha-business/src/main/java/jp/co/ha/business/food/service/NutritionService.java) を使います。週・月のグラフは日別表の値を読み取ります。[入力と障害時の試験](src/test/java/jp/co/ha/dashboard/food/service/NutritionDashboardServiceTest.java)

「運動・筋トレ」から [運動履歴](src/main/resources/templates/workout/history.html) を開き、運動または筋トレを登録できます。画面は [共通の運動記録処理](../ha-business/src/main/java/jp/co/ha/business/workout/) を直接使います。外部アプリで実績を操作する場合はキー発行時に運動操作を許可してください。

新規登録には SES で確認コードを受け取れるアドレスが必要です。送信の無効化、送信失敗や制限超過時には登録できません。[登録手順と制限](../ha-docs/content/03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md)と[ログイン試行の集計](../ha-docs/content/03_design/01_dashboard/設計書_1.0.ログイン機能.md)を参照してください。ブラウザー回帰テストでは専用の一時メールボックスに配送を置き換え、実際の確認コードを入力します。

## フロントエンドの開発

Node.js 26.15.1（[.nvmrc](.nvmrc)）と npm 12.2.3 を使います。以下のコマンドはリポジトリルートで実行します。依存関係は [package-lock.json](package-lock.json) で固定します。npm 12 で固定コミットの mailcheck を取得するため、[.npmrc](.npmrc) で URL 指定をルートの直接依存に限定しています。

```bash
npm --prefix ha-dashboard ci
npm --prefix ha-dashboard run dev
npm --prefix ha-dashboard run watch
```

`dev` は開発用に1回ビルドします。`watch` は初回ビルド後も変更を監視します。どちらも `target/generated-resources/dashboard/` に出力します。ビルドが終わったら Spring Boot の [ログイン画面](http://localhost:8080/login) を再読み込みします。

### Compose で起動する

[ローカル環境の準備](../ha-tools/docker/README.md#wsl2での起動) に従って `.env` を設定します。初回と Dockerfile、`package.json`、`package-lock.json` の変更時は開発用イメージをビルドします。

```bash
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml build --pull ha-dashboard
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml up -d ha-dashboard
```

イメージのビルド時に `npm ci` と `npm run build` を実行します。Compose 起動時は `/work/node_modules` の依存を使い、`node --run dev` で資材を生成してから Maven で Spring Boot を起動します。起動後にホストで `npm --prefix ha-dashboard ci` と `npm --prefix ha-dashboard run watch` を実行すると、bind mount を通じて変更が反映されます。

### Maven から起動する

JDK 25、Maven 3.10.3 と [ローカル接続設定](../ha-tools/docker/README.md#mavenでのビルド) を用意します。ホスト側の `watch` の初回ビルド後、別の端末で次を実行します。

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

- 全画面で [共通レイアウト](src/main/resources/templates/layout/ui/page.html) を使用します。[ui.ts](frontend/entries/ui.ts) が [Tailwind CSS](frontend/styles/ui.css) と [操作の共通処理](frontend/components/) を読み込みます。テンプレートの追加方法は[共通 UI](UI.md)を参照してください。
- [Alpine.js の CSP 対応版](https://alpinejs.dev/advanced/csp) を Vite で同梱し、共通入口でコンポーネントの登録後に一度だけ起動します。メニュー、モーダル、照会日付、お知らせの状態は画面内で管理します。テンプレートの式に利用者の値を埋め込まず、`unsafe-eval` や CDN は使いません。
- [グラフの入口](frontend/components/health-chart.ts)と Chart.js 4.6.4 は、描画領域が画面から120 px 以内に入ったときに読み込みます。[TOP のミニグラフと BMI メーター](frontend/components/indicators.ts)は[表の読み取り](frontend/components/charts/chart-table.ts)だけを共有し、読み込み前から表示します。
- [データ変換](frontend/components/charts/chart-data.ts)は代替表の順序と欠測を保ちます。[共通設定・凡例・ツールチップ](frontend/components/charts/chart-common.ts)と[配色](frontend/components/charts/chart-theme.ts)を各画面で共有します。[グラフの単体テスト](frontend/build/health-chart.test.ts)で値と表示形式を確認できます。
- メール候補のスクリプトは候補ボタンのある画面でだけ読み込みます。アイコンは Lucide 1.97.0 の使用分を同梱します。
- [入力補助](frontend/components/inputs.ts)は HTML の入力制約と進捗表示を使用します。[日付欄](frontend/components/dates.ts)は `yyyy/MM/dd` で入力し、フォームと運動登録の JSON では `yyyy-MM-dd` で送信します。エラー欄はサーバーの検証結果と共用し、Bean Validation と独自検証はサーバーで実行します。
- [メール候補](frontend/components/mail.ts)は Mailcheck 1.1.2 の単独 API を使います。npm レジストリに同版がないため、従来のソースと一致する[公式コミット](https://github.com/mailcheck/mailcheck/tree/cbc33a6f1af79c70f8d4a0dfc0b0140b7cd5f9cf)を npm の依存に指定しています。キャッシュのない環境での `npm ci` には `codeload.github.com` への接続も必要です。
- JS・CSS は Vite から配信します。[static/image](src/main/resources/static/image/) にはファビコン、ログインのイラスト、TOP の `lake.webp` と `goal.svg`を置きます。旧版から切り替える際は `clean package` で以前の `target/classes` に残った資材を取り除いてください。[削除一覧と理由](../ha-docs/content/04_plans/1351/tasks.md#1357-旧資産の削除)
- 画面専用の処理は `frontend/entries/<画面名>.ts` に置き、[vite.config.ts](vite.config.ts) の `entries` に追加します。対象画面から `th:replace="~{layout/assets :: 画面名}"` で対応するフラグメントを読み込みます。
- Vite は `META-INF/dashboard/manifest.json` の入口と静的 import から、ハッシュ付き JS・CSS を参照する `templates/layout/assets.html` を生成します。共通レイアウトが読み込む `ui` フラグメントは Thymeleaf の URL 式でコンテキストパスを補い、同一オリジンの `/static/assets/` を参照します。
- `npm --prefix ha-dashboard run build` は `typecheck`、`lint`、`test`、本番用の最小化ビルドを順に実行します。依存の監査は `npm --prefix ha-dashboard run audit`、Java を含む検証は [品質検証手順](../ha-docs/verification.md) を参照してください。

### グラフの実装

| 画面 | 描画元と操作 |
| --- | --- |
| [TOP](frontend/components/charts/overview-chart.ts) | [直近10件までの表](src/main/resources/templates/layout/health-chart.html)から1指標を選択します。 |
| [健康情報照会](frontend/components/charts/reference-chart.ts) | TOP と共通の表を使い、表示ページの8系列を個別に切り替えます。 |
| [期間分析](frontend/components/charts/analysis-chart.ts) | [日別表](src/main/resources/templates/login/analysis.html)と同じ集計値を使い、体重と移動平均・目標線、BMI、目標との差を切り替えます。期間は7・30・90日、1年または最大366日の任意期間です。 |
| [運動・筋トレ](frontend/components/charts/workout-chart.ts) | [数値表](src/main/resources/templates/workout/analysis.html)の対象列を棒または折れ線で描画します。全件が未測定の列は「未測定」と表示します。 |
| [栄養管理](frontend/components/charts/nutrition-chart.ts) | [日別表](src/main/resources/templates/nutrition/index.html)の摂取量と目標を描画し、欠測箇所では線を切ります。 |

## ブラウザー回帰テスト

主要4画面の [性能測定とアクセシビリティの確認結果](../ha-docs/content/04_plans/1358/results.md) に、Lighthouse の条件と変更前後の画像、実機で確認する項目をまとめています。

JDK 25、Maven 3.10.3、上記の Node.js と npm、Docker デーモンを同じ環境で利用できるようにします。リポジトリルートで `docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .` を実行し、Testcontainers 用の MySQL を用意します。Playwright のブラウザーも必要です。開発 DB、アプリの事前起動、AWS の認証情報は不要です。

```bash
npm --prefix ha-dashboard ci
npm --prefix ha-dashboard run e2e:install
npm --prefix ha-dashboard run test:e2e
```

Linux で OS 依存も導入する場合は、対応する Ubuntu などでインストール行を `npm --prefix ha-dashboard run e2e:install -- --with-deps` にします。ブラウザーは初回と Playwright の更新時に導入します。Maven や IDE が同じ `target/` を同時に書き換えないようにしてください。

- [実行設定](playwright.config.ts) は Chromium・Firefox・WebKit の各エンジンで PC（1440×900）、タブレット（820×1180）、スマートフォン（390×844）を検証します。タブレットとスマートフォンはタッチを有効にした画面幅のエミュレーションです。実機の Safari、仮想キーボードや端末固有の表示は別途確認します。Chromium の PC プロジェクトでは [#1354 の比較と検証](../ha-docs/content/04_plans/1354/tasks.md)に示す各幅でページ全体の横溢れも検査します。
- [#1359 の最終回帰](../ha-docs/content/04_plans/1359/tasks.md)に単日検索と健康情報APIキーの発行・一度だけの表示・失効の操作を追加し、TOP の同日10件の表示やセッションの維持を含めて[運動の登録・分析・再利用](../ha-docs/content/04_plans/1349/tasks.md)、[表示モードの切替と復元](UI.md#表示モード)、[食品検索と重量換算](../ha-docs/content/04_plans/1375/tasks.md)、[食事の登録・編集・再利用・削除](../ha-docs/content/04_plans/1376/tasks.md)、[栄養管理と摂取目標の変更](../ha-docs/content/04_plans/1378/tasks.md)、[AI健康分析の同意・実行・履歴・利用停止](../ha-docs/content/04_plans/1350/tasks.md#dashboard-の検証記録)、[健康情報・食事・筋トレの変更後の再分析](../ha-docs/content/04_plans/1350/tasks.md#総合検証と完了判定)、英語の地域設定での食事履歴の日付入力、体組成の範囲・相関エラーの修正を含む各組み合わせ27シナリオ、計243件を実行します。運動登録では種目・セットの上限、自重と距離の保存、通信失敗後の入力保持と二重送信防止も確認します。食品検索では同名の食品を調理状態で選び、150 g の換算値と出典、検索条件の復元を確認します。終了日の入力途中で「1日を指定」に切り替えて検索し、期間検索に戻すと再び終了日を入力できることを確認します。CSV 一括登録では、別の架空の一般利用者の行が混じると先頭の本人分も登録されないことを確認します。本人分だけの登録後は、健康情報 ID で絞り込んだ一覧・グラフ・CSV を照合します。
- TOP の比較画像を取得するときは環境変数 `DASHBOARD_TOP_SCREENSHOTS=true` を付けて `test:e2e` を実行します。Chromium で架空の10件を一括登録した直後の画面だけを `ha-dashboard/target/top/` にライト（`幅.png`）とダーク（`幅-dark.png`）で保存します。通常実行では画像を保存しません。
- [テスト用サーバー](src/test/java/jp/co/ha/dashboard/DashboardPlaywrightIT.java) は Spring Boot を `127.0.0.1` の空きポートで起動します。[HTTP 結合確認](../ha-docs/content/04_plans/1293/verification.md#ローカルでの再実行)では `-Ddashboard.e2e.port=8080` で従来のポートを指定できます。Flyway 適用済みの専用 MySQL を使い、[各シナリオ](e2e/dashboard.spec.ts) は新しいブラウザーコンテキストで実行し、ログインが必要な場合は架空の一般利用者を作成します。認証、CSRF、所有者判定、登録サービス、DB への保存と再照会は実際の処理を通します。
- メールアドレス暗号化用の外部鍵、登録 API の HTTP 通信、外部計算結果、お知らせ、問い合わせの分類・保存・通知、回復メールの受付・リンク照合・パスワード更新、メール送信、ログ送信と S3 をテスト内で代替します。計算値は固定です。一括登録ファイルはメモリーで受け渡し、ダウンロードは検査後に破棄します。照会 CSV とブラウザーの一時出力は JUnit の一時ディレクトリで管理し、専用 DB は Testcontainers が終了時に破棄します。
- [Java CI](../ha-infra/ci/buildspec-java-ci.yml) は `TARGET_MODULE=ha-dashboard` のとき、標準検証後にブラウザーを導入し、ビルド済み資材で `npm --prefix ha-dashboard run test:e2e:prebuilt` を実行します。ブラウザーの失敗は JUnit、Maven、npm 経由でビルド失敗になります。

### CSP の事前検証

架空データを使う隔離環境で、同じビルドを Report-Only、強制の順で検証します。標準検証直後に Bash で次のコマンドを実行します。

```bash
DASHBOARD_CSP_REPORT_ONLY=true npm --prefix ha-dashboard run test:e2e:prebuilt
DASHBOARD_CSP_REPORT_ONLY=false npm --prefix ha-dashboard run test:e2e:prebuilt
```

通常は設定を省略して強制します。`target/playwright.xml` は実行ごとに作り直すので、次のモードを開始する前に件数と失敗の有無を確認してください。違反レポートに回復 URL などが含まれる可能性があるため、収集先は設けていません。Playwright は `securitypolicyviolation` の件数を画面遷移後も保持し、違反・ページ例外・外部通信の試行があると失敗します。画面応答のヘッダーはローカル HTTP で確認し、HTTPS 時の HSTS は [セキュリティ設定のテスト](src/test/java/jp/co/ha/dashboard/config/DashboardConfigTest.java) で検証します。

### 失敗時の調査

`ha-dashboard/target/playwright.xml` とログの `[E2E]` でブラウザー、幅、ケース、失敗位置を確認し、該当する操作とテンプレートを照合して再実行します。XML がない場合はブラウザーの導入、Docker、Maven のコンパイルとサーバー起動を順に確認します。CI では同じ XML を JUnit レポートに収集します。入力値やセッションを残さないため、例外本文・DOM・画像・動画・トレースは収集しません。

IDE の自動ビルド後に JUnit が `ClassNotFoundException` でテストを検出できず、`target/test-classes` に未解決のクラスがある場合は、IDE のビルドが終わってから `mvn -f ha-dashboard/pom.xml clean`、`npm --prefix ha-dashboard run test:e2e` の順で資材とクラスを再生成します。

## 画面一覧

- ログイン画面・TOP
- 一般利用者作成画面
- 利用者設定変更画面
- パスワード再設定画面
- 健康情報登録画面
- 健康情報一括登録画面
- 健康情報照会画面
- 健康情報詳細画面
- 肺活量計算画面
- カロリー計算画面
- お知らせ画面・問い合わせ・エラー画面

## ログ
- 文字コード：UTF-8
- 配置先：
    - local環境：/var/app/log/
    - dev環境：/var/app/log/
    - ファイル名：dashboard-${log_level}.log
