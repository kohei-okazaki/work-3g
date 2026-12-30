# Phase 4　フロントエンドの更新結果

[対象 #1443](https://github.com/kohei-okazaki/work-3g/issues/1443) · [進捗](tasks.md) · [更新前の版と候補](plan.md#フロントエンド) · [更新前の監査](plan.md#監査結果)

2026-12-30（JST）、Phase 3 完了後の `b6a9da242` から開始した。調査時の `2bbd505af` から3組の依存宣言・ロックに差分なし。Windows 11 x64、Git Bash、Corretto 25.0.5.1+2、Maven 3.10.3 で検証した。ツールは検証プロセスの PATH に指定し、端末の既定版は変更していない。

## 採用版

[Node.js の LTS](https://nodejs.org/en/about/previous-releases) と[配布一覧](https://nodejs.org/dist/index.json)、[npm レジストリ](https://registry.npmjs.org/npm/latest)の各パッケージの安定版・engines・peer を再照合した。3モジュールとも Node.js 26.15.1、npm 12.2.3 を `engines`・`packageManager` に記載し、Dashboard の [.nvmrc](../../../../ha-dashboard/.nvmrc) も更新した。公式 ZIP は SHA-256 照合済み。同梱 npm は 11.21.3 のため 12.2.3 を別途導入した。

| 対象 | 更新した直接依存と開発依存 | 維持した版 |
| --- | --- | --- |
| [Dashboard](../../../../ha-dashboard/package.json) | Vite 8.4.6、Chart.js 4.6.4、lucide 1.97.0、@types/node 26.6.12、typescript-eslint 8.79.0、Playwright 1.66.1 | Tailwind CSS と @tailwindcss/vite 4.3.5、@alpinejs/csp 3.17.6、ESLint 10.17.0、@eslint/js 10.0.1、TypeScript 6.0.3、mailcheck |
| [管理画面](../../../../ha-root-front/package.json) | Vuetify 4.4.2、Axios 1.23.0、DOMPurify 3.5.2、Sass 1.109.0、Playwright 1.66.1、Vitest と coverage-v8 5.1.2、Nuxt Test Utils 4.5.0、ESLint 10.17.0、eslint-plugin-vue 10.14.0、globals 17.15.1、vue-tsc 3.4.5 | Nuxt 4.7.1、Vue 3.5.48、@mdi/font 7.4.47、cross-env 10.1.0、Vue Test Utils 2.6.0、happy-dom 21.0.4、vue-eslint-parser 10.5.1、TypeScript 6.0.3 |
| [HA Docs](../../../package.json) | Vuetify 4.4.2、DOMPurify 3.5.2、Mermaid 13.0.0、PostCSS 8.5.35、Commander 15.1.0、Sass 1.109.0、テスト用 marked 18.4.5 | Nuxt 4.7.1、Vue 3.5.48、@mdi/font 7.4.47、Nuxt Content 3.17.1、vuetify-nuxt-module 0.19.5 |

- [typescript-eslint](https://registry.npmjs.org/typescript-eslint/8.79.0) の peer は TypeScript 6.1 未満、管理画面の vue-tsc 配下の [@volar/typescript](https://registry.npmjs.org/@volar/typescript/2.5.0-alpha.3) と @volar/language-service は 7 未満。[Vite](https://registry.npmjs.org/vite/8.4.6) の Sass は ^1.70.0。TypeScript 7.1.2 は管理画面も含め型検査と lint の対応後、Sass 2.3.0 は Vite 対応後に再検討する。vuetify-nuxt-module の latest は 1.0.0-rc.9 で安定版を維持。`npm outdated --json` の終了1は各画面でこれらの該当項目だけだった。
- [mailcheck の固定コミット](https://github.com/mailcheck/mailcheck/compare/1.1.2...cbc33a6f1af79c70f8d4a0dfc0b0140b7cd5f9cf) は 1.1.2 タグより17コミット先。npm 1.1.1 への降格、未リリースの master とベータへの変更は見送った。次の安定版で入力候補を再比較する。[npm 12 の URL 制限](https://docs.npmjs.com/cli/v12/using-npm/config/#allow-remote)に合わせて Dashboard のみ `allow-remote=root` とした。ロックの URL と integrity は従来どおり。
- Nuxt 2本は esbuild と @parcel/watcher のインストールスクリプトを許可せず、OS 別の任意依存を使う。両ビルド・開発サーバーで動作を確認。Vite 8.4.6、Rolldown 1.6.0 へ更新し、Nitro v3 用の 1.3.4、Rollup 4.71.1、Docs の esbuild 0.25.12 と 0.28.2 は親の制約を維持した。Nuxt の compatibilityDate は両方とも 2026-04-28 のまま。vue-tsc 3.4.5 が間接的に要求する @volar/typescript は 2.5.0-alpha.3 の完全指定。Docs の vscode-jsonrpc は @volar/language-service の依存範囲が変わり 10.0.2 から 8.2.0 に戻った。上位の要求を優先した。
- Docs の設定を ES モジュールとして明示し、既存の CommonJS 設定は .cjs に分離した。[Mermaid 13 の移行ガイド](https://github.com/mermaid-js/mermaid/blob/mermaid%4013.0.0/packages/docs/config/migration.md)と実際の `LOOK_REMOVED` 警告を確認。旧 look と dagre 指定を除き、[描画ごと](../../../lib/mermaid.mjs)に旧版の配色 classic / classic-dark と strict を指定した。遅延読込を維持し、[掲載対象の図のテスト](../../../tests/mermaid.test.mjs)を追加。更新直後は Mermaid の間接依存から marked が外れ、既存の [リンク検査](../../../tests/links.test.mjs)が起動できなかったため開発依存に明記した。

## ロックと脆弱性検査

npm 12 で `--package-lock-only` を使うと、バンドルを含む @parcel/watcher-wasm と @tailwindcss/oxide-wasm32-wasi の公式 tarball 取得で EALLOWREMOTE になった。採用ロックは各宣言と .npmrc を空ディレクトリにコピーし、npm 12.2.3 の通常の `npm install --strict-peer-deps` で生成した。marked の追加も npm 12 の install を使用。3件とも `npm ci` と `npm ls --all` は終了0。直接依存の宣言・ロック・実体が一致し、ロック内の取得 URL にはすべて integrity があり、更新前と同じ配置・同じ版の integrity 変更はない。プラットフォーム別の任意依存を含むエントリ数はルートを除き 179 / 740 / 896。

管理画面と Docs で node-forge を 1.4.5 から 1.6.0、tar を 8.0.2 から 8.2.3、全 UI の minimatch を 11.0.31 に更新した。上書きの要否を比較する一時ロックだけは同梱 npm 11.21.3 の `--package-lock-only` で生成し、npm 12 で監査した。以下は1件ずつ外した場合の波及先を含む件数。実験用の結果は `target/1443/variants/` に分離した。

| 指定 | 外した場合 | 判断 |
| --- | --- | --- |
| 両 Nuxt の @mapbox/node-pre-gyp → tar | ^7.4.0 が 7.5.24 を選び、各 High 1 | 8.2.3 に固定 |
| 両 Nuxt の archiver → readdir-glob | 3.0.1 が minimatch 10.2.6 を導入、各 Medium 9 | 4.0.1 に固定 |
| 管理の js-beautify → editorconfig / glob | 個別に外すと 3.0.2 / 13.0.7、Medium 6 / 4 | 4.0.3 / 14.0.9 に固定。glob 15 は上位依存の対応待ち |
| Docs の @nuxt/content → zod | 3.25.76 が入り High 2 | 4.6.7 を維持 |
| Docs の langium / lodash-es / uuid | Mermaid 更新後に経路なし。個別に戻しても検出0件 | 3指定を削除 |

[検査手順](../../../verification.md#脆弱性検査)の `security.py npm` と `security.py ha-dashboard` を最終ロックで再実行。両コマンドの終了値は0。開発・任意・peer 依存を含む。Dashboard は Java 検証内の npm audit も合格した。

| npm audit | 更新前 Critical / High / Medium / Low / 不明 | 更新後 同順 | 終了値 | レポート |
| --- | --- | --- | --- | --- |
| Dashboard | 0 / 0 / 1 / 0 / 0 | 0 / 0 / 0 / 0 / 0 | 0 | target/security/ha-dashboard.json |
| 管理画面 | 0 / 2 / 1 / 8 / 0 | 0 / 0 / 0 / 0 / 0 | 0 | target/security/ha-root-front.json |
| Docs | 0 / 2 / 1 / 8 / 0 | 0 / 0 / 0 / 0 / 0 | 0 | target/security/ha-docs.json |

npm の未修正指摘・承認例外・例外期限なし。既存コンテナイメージの判定はこの結果で置き換えない。

## 回帰テスト

- `bash ha-tools/scripts/verification/java.sh ha-dashboard` は終了0。依存先を含め JUnit 963件、失敗・スキップ0。Checkstyle 0、SpotBugs 既知33、新規0。Dashboard は261件、JaCoCo 行97.52%、分岐89.47%。Maven の npm ci、型、ESLint、Node テスト、Vite ビルドが成功。実行 JAR のマニフェスト、Thymeleaf 断片、入口 JS・CSS、遅延読込するグラフとメールの JS が生成物とバイト単位で一致した。
- `npm --prefix ha-dashboard run test:e2e:prebuilt` は Chromium・Firefox・WebKit の各 PC、タブレット、スマートフォンで21件ずつ全189件成功。スキップ0。CSP 強制下でログイン、登録・照会、Chart.js、CSV、表示切替を確認した。結果は `ha-dashboard/target/playwright.xml`。
- 管理の `bash ha-tools/scripts/verification/frontend.sh` は ESLint、型、Vitest 236件が成功。行96.25%、分岐91.57%。初回は他の検証と重なり appShell と listEdits の2件が5秒でタイムアウトした。設定は変えずに2ファイル52件、全体の順に再実行して合格した。local / dev ビルドと dev 静的生成は終了0。local の接続先と dev 用のテスト URL `https://api.example.test/api/root/` を出力で確認した。Playwright はテスト用応答で18件成功。ログイン、セッション復元、権限別操作、検索、ページング、登録・編集・削除・再試行を含む。撮影時に `RootSessionPlaywrightIT` で管理 API と専用 MySQL を使ったセッション復元・更新・ログアウトも1件成功。
- Docs は単体62件、静的生成、配信物検査6件が成功。Nuxt Content の組み込み SQLite、検索、画像と配信対象、非掲載原本の除外、Markdown の図151点（フロー89、シーケンス59、ER 3）の両テーマでの描画を検証した。静的出力をループバック配信し、Chromium の 1440×900 と 390×844 で日本語記事の直接表示・再読込、階層メニュー、全文検索、目次、次の記事への移動、画像・図の拡大、テーマ切替、Wiki のライブラリ一覧・構成図3点を確認した。
- Docs の静的生成では @nuxt/vite-builder 4.7.1 が内部設定する css.devSourcemap に Vite の非推奨警告が残った。プロジェクト内に直接の指定はない。Nuxt 更新時に再確認する。

## 画面比較

Windows の検証用コピーで、同日に更新前の `b6a9da242`（Node 24.15.0、Playwright 1.65.2）と更新後（Node 26.15.1、Playwright 1.66.1）をそれぞれ撮影。PC 1440×900、スマートフォン 390×844 で、[既定の比較条件](../../../screenshots/config.mjs)（差分率 0.0015%、色チャンネル許容差1）を維持した。全対象の `npm run screenshot:capture` と、管理の CSS 調整後の `npm run screenshot:rootfront` はともに終了0。

- 依存更新直後の `npm run screenshot:check` は設計書原本に対し PASS 120、CHANGED 130、終了2。同日に撮影した更新前と[同じ比較処理](../../../screenshots/compare.mjs)で照合すると Dashboard は全162枚の PNG が一致、管理は88枚中47枚で差分があった。
- Vuetify 4.4.2 では入力値とラベルの色から親要素の透明度が除かれ、ダイアログでは描画レイヤーの変更で文字の縁に差が出た。[共通 CSS](../../../../ha-root-front/assets/baseLayout.css) で文字色を継承し、ダイアログの `will-change` を従来の auto に戻した。Vuetify と同じレイヤーに置き、エラー色の規則を優先した。dev 静的生成物をテスト用 HTTPS オリジンで開き、両画面幅でログイン ID の文字色が親と一致し、空欄送信後に両ラベルがエラー色 `#B22437` になることを確認した。
- 調整後の更新前後比較は Dashboard 162枚、管理88枚すべて PASS、終了0。管理の画像寸法に変化なし。色差が許容差1を超えた箇所は最大で PC 5ピクセル、スマートフォン2ピクセル。型・lint・単体236件、両ビルド、dev 静的生成、E2E 18件、管理 API 結合も再実行して成功した。

- ブラウザー版による影響も切り分けた。更新前の検証用コピーでテストランナーだけを更新後と同じ Playwright 1.66.1（Chromium 161.0.8219.4）に揃えて再撮影し、同じ OS・フォント・ブラウザーでも全250枚が許容内だった。設計書原本との差分判定も更新前の Chromium 159 と同じ96枚。集計は `target/1443/same-browser/summary.json`、原本比較は `target/1443/reference-161/check.json`。

| 比較した画面 | Dashboard 一致 / 差分 | 管理 一致 / 差分 | 合計 PASS / CHANGED | 終了値 |
| --- | --- | --- | --- | --- |
| 設計書原本と更新前 | 94 / 68 | 60 / 28 | 154 / 96 | 2 |
| 設計書原本と更新後（CSS 調整済み） | 94 / 68 | 59 / 29 | 153 / 97 | 2 |
| 同日撮影の更新前と更新後（CSS 調整済み） | 162 / 0 | 88 / 0 | 250 / 0 | 0 |

各比較とも NEW / FAILED / SKIPPED は0。表は Dashboard と管理の最終取得分を集計した。「一致」には許容範囲内を含む。保存原本と差のある97枚のうち96枚は更新前にも差があった。例として管理者設定の確認画面 `7.2/edit-confirm-sp` はダイアログ背面のスクロール位置が原本と異なる。追加の1枚 `7.7/create-sp` は原本との差が4から5ピクセルに増えた。更新前後で異なるのはヘッダーの1ピクセルだけ。画面仕様の変更はなく、保存原本は差し替えていない。原本を更新する場合は [画面キャプチャ手順](../../../README.md#画面キャプチャの自動取得) に沿って対象ごとに再確認する。

ローカルの集計は `target/1443/capture-results.json`。原本比較は `target/1443/shots/ha-docs/.screenshots/` の Dashboard `6198e721-4301-434d-9c22-9a2e0079836e`、管理 `cb820da1-c32b-4611-b7eb-ca56cc8cc1e4` の各 `check.json`。更新前との比較は `target/1443/same-day/result/check.json` の Dashboard 分と `target/1443/final-root/result/check.json`。

## Phase 5 への引継ぎ

- [Dashboard の Node ステージ](../../../../Dockerfile.ha-dashboard) は 24.15.0、[管理画面](../../../../Dockerfile.ha-root-front) は 24。両方で採用 Node と npm を明示し、Dashboard は npm ci より前に `ha-dashboard/.npmrc` も COPY する。コンテキストからの除外を確認する。Linux x64 の glibc / musl 用 Rolldown・Tailwind・watcher の任意依存はロックにある。省略せずに各ステージで再検証する。
- [Java CI](../../../../ha-infra/ci/buildspec-java-ci.yml)、[管理・Docs CI](../../../../ha-infra/ci/buildspec-ha-root-front-ci.yml)、[管理生成](../../../../ha-infra/cd/buildspec-ha-root-front-cd-dev.yml)、[配布](../../../../ha-infra/cd/buildspec-ha-root-front-deploy-dev.yml)、[週次監査](../../../../.github/workflows/security.yml) は Node 24 系。採用版の導入、キャッシュの切替、Playwright 1.66.1 用ブラウザーの導入と監査の終了値を確認する。
- 実機の Safari・仮想キーボード、Linux・コンテナでの再ビルドと Trivy、リモート CI/CD と配備先は未検証。イメージを再検査するまで配布は保留。AWS 反映、実データの更新、既存画像の差替えは行っていない。
- GitHub で対象・親・後続 Issue、mailcheck の履歴と Mermaid の移行資料を確認した。Context7 は Mermaid 13.0.0、Playwright のブラウザー指定、npm の latest、Nuxt の main を参照。後二者は対象版のレジストリ・同梱資料で補完。Docker MCP でデーモンへの接続を確認。Springdocs の 4.2 系実行 JAR 検索は HTTP への転送が拒否されたため、[Spring Boot 4.2.0 の配置仕様](https://docs.spring.io/spring-boot/specification/executable-jar/nested-jars.html)と実際の 4.2.1 の JAR で照合した。
