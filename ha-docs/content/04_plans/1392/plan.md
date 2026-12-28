# HA Docs の現行構成と移行方針

[受入条件](spec.md) · [移行方針](plan.md) · [ページ対応表](pages.md) · [Markdown 一覧とリンク](markdown.md) · [検証記録](tasks.md)

**既存 84 URL を維持し、許可した原本を `/docs/` 配下で表示する。** No.2 ではデータの生成と取得を確認した。No.3 では 3 資料の入口を生成し、[静的配信の方式](#4-静的配信の判断)を決定した。設計図は Markdown に集約し、入力操作や Wiki の表示には Vue を使う。

## 設計書の一本化

[ページ対応表](pages.md)の旧設計書65件を廃止し、[転送先の定義](../../../lib/design-redirects.mjs)で旧 URL を保持する。入口と一覧は機能一覧内の分類へ、個別ページは設計番号から解決した記事へ転送する。TOP、健康情報詳細、一般利用者設定は該当する画面の見出しを指定する。転送ページをメニュー、検索、前後移動に含めない。

以下の移行初期の調査・検証記録にある Vue ルートの維持方針は、設計書についてはこの転送方式に更新した。

## No.17–19 の進め方

1. 原本から Collection、静的データ、検索とブラウザ表示までを追い、対象外資料の識別文字列、機密情報、Markdown の解釈、図の設定を検査する。配信権限は変更しない。
2. 同一のローカル静的 HTTP 配信と Chromium で導入前・No.16・改善後を比べる。検索用データと図が必要になる時点を分け、再訪時の処理を減らす。大量追加の試験は通常配信と隔離する。
3. [README](../../../README.md) を管理手順の参照先にし、作業指示と構成図の説明をそろえる。生成物の変更は同一世代をまとめて配信し、問題時は直前の承認済み一式に戻す。

### No.17–19 で確定した構成

- [原本の一覧](../../../lib/content-inventory.mjs)を起点にする。シンボリックリンクを経由せず、明示したディレクトリと個別指定の資料から通常ファイルを列挙する。掲載前の確認を[混入検査](../../../lib/publication.mjs)と[生成物テスト](../../../tests/static/output.test.mjs)で補う。設定や本文をブラウザの表示制御だけで保護しない。
- [静的配信](https://content.nuxt.com/docs/deploy/static)では、[検索用ルート](../../../server/routes/docs-search.bin.get.ts)が [queryCollectionSearchSections](https://content.nuxt.com/docs/utils/query-collection-search-sections) で抽出した節を gzip 圧縮する。[検索欄](../../../components/AppSearch.vue)にフォーカスしたときに一度だけ取得し、[DecompressionStream](https://developer.mozilla.org/en-US/docs/Web/API/DecompressionStream) で展開する。展開 API が使えない場合は Vue ページ等の情報を検索し、記事では GitHub の原本を案内する。検索のためにファイルが 1 つ増えるが、TOP の検索だけで本文ダンプと WASM を取得する負担を抑えられる。
- [NuxtLink の先読み](https://nuxt.com/docs/4.x/api/components/nuxt-link)をリンクのフォーカス・ホバー時に限定する。本文と前後情報は静的配信時だけ直近 3 件をページ内のメモリに保ち、再読み込みで破棄する。[Markdown 内の図](../../../components/ArticleCode.vue)は画面から 400px 以内に入るまで描画を待つ。既存 Vue の図の処理は維持する。
- Shiki は Nuxt Content 標準の言語に加え、公開記事のフェンスに現れた対応言語だけを追加する。現行ブラウザ向けの [MDI](../../../assets/icons.scss) はパッケージのアイコン名とコードを使い、WOFF2 のみ配信する。
- [管理ルール](../../../AGENTS.md)から [README](../../../README.md) を参照する。業務 API の契約、データモデル、認可仕様や既存の業務要件 ID に変更はない。サイト固有の要件は [AC-27〜29](spec.md#no1719-の受入条件) に対応付ける。

## No.5–16 の実装順序

1. Collection の型と既定値を定め、詳細画面へ反映する。記事の公開範囲は No.4 を維持する。
2. Content のナビゲーションと見出しを Phase 1 のメニューと目次で使う。検索時に本文を節ごとに取得し、既存ページと統合する。
3. Markdown の要素、コード、Mermaid、リンクを順に検証する。原本は GitHub から引き続き参照できる形を保つ。
4. 同じ順序で前後移動と TOP の一覧を実装し、原本の閲覧・編集を共通化する。静的配信で記事の追加・除外と既存機能を確認する。

### No.5–16 で確定した構成

| 処理 | 設計と根拠 |
| --- | --- |
| 原本と画面 | [page 型の標準項目](https://content.nuxt.com/docs/collections/define)に[表示・検索項目](../../../lib/content-metadata.mjs)を追加した。変換前にタイトルとリンクを解決し、[解析後のフック](https://content.nuxt.com/docs/advanced/hooks)で公開パス、分類、並び順を付ける。最初の H1 の ID を画面タイトルに移し、導入段落のリンクを残す。更新日は明示した有効な日付だけを使う。 |
| 階層と前後移動 | [queryCollectionNavigation](https://content.nuxt.com/docs/utils/query-collection-navigation) の結果を[静的 JSON に生成](../../../server/routes/docs-navigation.json.get.ts)し、TOP、サイドメニュー、パンくずで共有する。各記事では [queryCollectionItemSurroundings](https://content.nuxt.com/docs/utils/query-collection-item-surroundings) を使い、同じ `sortKey` で並べる。カテゴリ・フォルダ・指定順または連番・原本名の順に比較する。Vue の並びは維持する。 |
| 検索 | 初回フォーカス時に [queryCollectionSearchSections](https://content.nuxt.com/docs/utils/query-collection-search-sections) で `search` が有効な記事を節に分ける。[検索処理](../../../lib/search.mjs)で NFKC 正規化・小文字化し、各語の部分一致を確認する。タイトル・見出しを優先し、同じ記事では最上位の節だけを表示する。95 件で要件 ID と日本語を検索でき、あいまい一致や分かち書きは不要だった。Fuse.js・MiniSearch は追加せず、既存の本文データと Vue の検索情報を再利用する。 |
| 表示とリンク | [Content の Markdown 設定](https://content.nuxt.com/docs/getting-started/configuration)で言語と両テーマを指定し、生成時に Shiki で強調する。任意の MDC 記法を無効にし、開閉記法と改行を構造化する。[コード表示](../../../components/ArticleCode.vue)から既存の Mermaid を呼び出す。GitHub の閲覧・編集リンクは原本のパスを区切りごとに符号化する。既存 Wiki の規約・手順は従来どおり既定ブランチを参照する。 |

通常の追加手順は [README](../../../README.md#markdown-を追加するとき)、結果は[検証記録](tasks.md)を参照。以降の節の導入前・各段階の数値は当時の比較用に残す。

## No.4 の取込方針

要件・基本設計・詳細設計の 3 ディレクトリは配下の Markdown を原本から列挙する。ここには[要件トレーサビリティ](../../01_requirements/要件トレーサビリティ.md)、[用語集](../../01_requirements/00_system/用語集.md)、[実行環境と運用](../../02_basic-design/09_infrastructure/実行環境と運用.md)も含む。既存の 3 入口は URL と TOP のカードを保つ。追加記事は第 3 節の規則で公開 URL を決め、一覧から取込対象、生成先、相対リンク、既存検索の対象を共通化する。

作業計画は本文とリンクを確認した [Phase 1 の実装計画](../1391/plan.md) を選んだ。開発・運用資料は Wiki から参照する[品質検証手順](../../../verification.md)を選んだ。どちらも個別に指定する。その他の計画・証跡、AWS の SQL・JSON、ルートの開発規約や履歴、OpenAPI・DB 資料は取込対象外とする。

- [掲載規則](../../../lib/navigation.mjs)と[ファイルの列挙](../../../lib/content-inventory.mjs)を分けた。Node.js が原本を列挙し、[Collection の source](https://content.nuxt.com/docs/collections/sources) に対象ファイルを明示する。検証手順だけは `cwd` を `ha-docs/` にする。ブラウザには `appConfig` でタイトル・パス等の一覧を渡す。本文のコピーを検索用に持たない。
- 既定の `path` は 95 原本に対して 87 種類だった。日本語・連番を維持して URL を決め、[解析後フック](https://content.nuxt.com/docs/advanced/hooks)で `path` に反映する。公開 URL の末尾の `/` は [queryCollection の path](https://content.nuxt.com/docs/utils/query-collection) が除くため、保存時も除く。原本の `id` と `stem` は維持する。
- 原本パスを基準に記事相互のリンクを解決する。MDC が数字で始まる見出し ID に付ける `_` をサイト内のフラグメントにも反映する。設計例の `<ID>` は文字列として表示する。
- 追加・改名時は開発サーバーの再起動と静的再生成で一覧を更新する。[追加手順](../../../README.md#markdown-を追加するとき)に従い、掲載の可否は検索やメニュー設定と分けて確認する。

## No.2 で採用した構成

- [Nuxt 設定](../../../nuxt.config.ts)で `@nuxt/content@3.17.1` と `experimental.sqliteConnector: "native"` を登録した。Node.js 24.15.0 で追加の DB パッケージは不要。開発時の SQLite は `.data/content/` に生成される。
- [docs Collection](../../../content.config.ts) は page 型。TOP の要件定義・基本設計の README と詳細設計の機能一覧のみを明示した。画面からのリンクがなくても生成されるため、93 件への拡大は公開範囲とパスを確認してから行う。
- `queryCollection('docs')` で取得した `stem` は日本語も含め拡張子を除く原本のパスを保持する。既定の `path` は `03_design/機能一覧.md` が `/03_design`、要件の README が `/01_requirements/readme` になった。これらをそのまま公開 URL に使わず、No.4–6 で第 3 節の対応を検証する。
- Content が指定する Zod 3 系には [High の指摘](https://github.com/advisories/GHSA-mrhx-c7xc-m3w5)がある。[package.json](../../../package.json) で Content 経由のみ 4.6.7 に固定した。宣言範囲外のため、Content 更新時に解除可否を再確認し、No.5 で独自スキーマを導入する際に変換結果もテストする。[検証記録](tasks.md)

## 1. 導入前のバージョンと互換性（No.1）

[package.json](../../../package.json)、[package-lock.json](../../../package-lock.json)、`npm ls --depth=0` を照合した。調査日は 2026-12-25。管理画面とは別の npm パッケージである。

| 対象 | 宣言 | ロック・実行環境 | 判断 |
| --- | --- | --- | --- |
| Node.js | `^22.22.3 \|\| ^24.15.0 \|\| >=26.0.0` | 24.15.0、npm 11.12.1 | 現行 Nuxt と同じ範囲。CI の 24 系も下限を確認する |
| Nuxt | `^4.7.1` | 4.7.1 | `@nuxt/kit` も 4.7.1 |
| Vue | `^3.5.48` | 3.5.48 | Vuetify の Vue 要件を満たす |
| Vuetify / vuetify-nuxt-module | `^4.3.0` / `^0.19.5` | 4.3.0 / 0.19.5 | モジュールの Nuxt 要件は 3.15.0 以上 |
| Mermaid / DOMPurify | `^12.2.0` / `^3.5.0` | 12.2.0 / 3.5.0 | 既存の描画とサニタイズを維持 |
| MDI / Sass | `^7.4.47` / `~1.106.1` | 7.4.47 / 1.106.1 | 現行テーマを利用 |
| `@nuxt/content` | 未宣言 | 未導入 | 調査時の npm `latest` は [3.17.1](https://github.com/nuxt/content/releases/tag/v3.17.1) |

**候補版の宣言上は導入可能。** [3.17.1 のモジュール](https://github.com/nuxt/content/blob/v3.17.1/src/module.ts#L75-L83) の互換条件は `>=4.1.0 || ^3.19.0`。`npm view @nuxt/content@3.17.1` で確認できる Node.js 要件は `>=20.19.0`、`@nuxt/kit` 依存は `^4.7.1`。Vue・Vuetify の直接の peer 指定はない。既存の overrides を維持し、解決される間接依存、Vuetify 共存、ビルドの可否は No.2 で確かめる。

- 開発・ビルドには [SQLite コネクター](https://content.nuxt.com/docs/getting-started/configuration#experimentalsqliteconnector)の `experimental.sqliteConnector: 'native'` を第一候補とする。現行 Node で `node:sqlite` の存在を確認した。[3.17.1 の判定](https://github.com/nuxt/content/blob/v3.17.1/src/utils/database.ts#L218)と CI での非対話起動を確認し、利用できない場合だけ対応する追加ドライバーを比較する。
- 静的配信後のクライアント問い合わせは [ブラウザ内の SQLite / WASM](https://content.nuxt.com/docs/deploy/static) を使う。[実装](https://github.com/nuxt/content/blob/v3.17.1/src/runtime/client.ts#L115)には WebAssembly を利用できない場合のサーバー問い合わせ経路がある。静的環境でその経路に依存しないことを実測する。
- Context7 は Content 3.17.0、Nuxt は `main` の資料を返した。版固有の判断には上記のタグ付きソース、npm メタデータ、手元の 4.7.1 の実行結果を使った。

## 2. 導入前の生成と画面（No.1）

| 項目 | 基点で確認した内容 |
| --- | --- |
| [Nuxt 設定](../../../nuxt.config.ts) | `compatibilityDate: "2026-04-28"`、`srcDir: "."`。assets、layouts、middleware、pages、plugins を同名ディレクトリに、public を `static/` に指定。日本語、タイトル・説明、viewport、favicon 2 種。 |
| UI | 登録モジュールは `vuetify-nuxt-module` のみ。競合防止の `prefixComposables: true`、`assets/variables.scss`、MDI、`assets/baseLayout.css` を使う。既定は light。実際の選択は保存値 `ha-docs.theme`、OS の順。 |
| 配信 | `ssr: false` の SPA。明示的な prerender ルートや動的ページはない。`npm run dev` は 127.0.0.1:8085、`build` は `nuxt build`、`start` は `nuxt preview`、`generate` は `nuxt generate`。配信単位は `.output/public/` 一式。 |
| 出力 | 84 URL の `index.html` と `200.html`、`404.html`、共通アセットを生成。全 HTML の `#__nuxt` は空で、記事はブラウザで描画する。[実測](tasks.md) |
| 案内と検索 | [navigation.mjs](../../../lib/navigation.mjs) の 8 セクション、83 文書、TOP の 8 カード。要件・基本・詳細は GitHub に遷移する。カテゴリ・タイトル・説明・パス等を NFKC と小文字で正規化し、空白区切りの全語を部分一致検索する。本文の索引はない。 |
| 詳細 | [AppNavigationLayout](../../../components/AppNavigationLayout.vue) は `findDocument` が見つからないと TOP 用レイアウトになる。既存配列の添字で前後ページを決める。新しい詳細にも文書情報を渡し、未知のパスは 404 に分ける。 |
| 目次 | [usePageHeadings](../../../composables/usePageHeadings.js) が記事の H2・H3 と DOM 変化・スクロールを監視。[headings.mjs](../../../lib/headings.mjs) は既存 ID を優先し、重複に連番を付ける。展開パネルの見出しも対象。 |

### 図を残す理由

設計書の処理フローは原本の Mermaid 図を[共通コンポーネント](../../../components/Mermaid.vue)で描画する。[クライアント専用プラグイン](../../../plugins/mermaid.client.js)の安全設定、テーマ切替と実寸表示は維持する。

Markdown の Mermaid フェンスも同じコンポーネントへ渡す。現状の失敗表示は固定メッセージなので、No.12 で原文をエスケープして表示し、拡大・テーマ切替・遷移中の再描画を検証する。[AppFormattedText](../../../components/AppFormattedText.vue) の DOMPurify はリストと改行に限定した別処理で、Mermaid の返却 SVG や Markdown 全体を処理するものではない。既存制限を保ち、許可する HTML、コンポーネント、URL を独立に絞る。

## 3. 原本・URL・重複の扱い

1. [一覧](markdown.md)で確認した要件・基本設計・詳細設計の 93 件を最初の審査対象にする。[page 型 Collection の source](https://content.nuxt.com/docs/collections/sources) で許可したディレクトリの Markdown に絞り、例外を除外する。作業計画は個別許可とし、ほかの資料は原則 GitHub 参照。新規カテゴリを自動公開しない。掲載外の本文・パス・画像が HTML、JSON、検索索引、[公開 Collection の SQL ダンプ](https://github.com/nuxt/content/blob/v3.17.1/src/module.ts#L176-L191) に入っていないことを検査する。
2. [ページ対応表](pages.md)に従い、原本の相対パスとサイト URL の対応をビルド時に一度だけ作る。旧設計書の65件には転送先を設定し、残りの19件では従来の Vue ルートを使う。Markdown だけを `pages/docs/[...slug].vue` で処理する。原本パスから公開 URL と文書を一意に特定できるようにし、同じ表からリンク・メニュー・検索結果・静的生成対象を得る。
3. 最上位ディレクトリを下表の接頭辞に置き換え、以降の階層とファイル名を保つ。`.md` を取り、`README.md` は親に割り当て、末尾に `/` を付ける。例はデコード表示。日本語・空白等はリンク出力時に区切りごとに一度だけ符号化する。[既定のパス生成](https://github.com/nuxt/content/blob/v3.17.1/src/utils/content/transformers/path-meta.ts#L43)には番号や index の処理と slugify がある。日本語、`01_`、README の期待値をテストし、必要なら[解析後フック](https://github.com/nuxt/content/blob/v3.17.1/src/utils/content/index.ts#L220)で原本と対応づける。空のキー、既存 URL との競合、大小文字・Unicode 正規化後の重複は生成エラーにする。

| 原本の例（`content/` 基準） | 新 URL 案 |
| --- | --- |
| `01_requirements/README.md` | `/docs/requirements/` |
| `01_requirements/02_api/要件定義書.md` | `/docs/requirements/02_api/要件定義書/` |
| `02_basic-design/README.md` | `/docs/basic-design/` |
| `03_design/機能一覧.md` | `/docs/design/機能一覧/` |
| `03_design/03_batch/設計書_3.4.AWS SQS取込バッチ.md` | `/docs/design/03_batch/設計書_3.4.AWS SQS取込バッチ/` |
| `04_plans/1391/plan.md` | 許可した場合のみ `/docs/plans/1391/plan/` |

**相対リンク**は元ファイルの親を起点にフラグメントとパスを分け、符号化を一度解いて正規化する。リポジトリ外へ出る参照や危険なスキームを拒否する。掲載 Markdown は上の対応表と見出し ID に変換する。GitHub 参照を許可したファイルは `blob`、ディレクトリは `tree`、編集は `edit` を使う。リポジトリとブランチは一元管理し、既存の `HEAD` 固定リンクも確認する。非公開情報への導線は生成せず、参照元の掲載可否も見直す。外部 HTTPS リンクは維持する。ソース上のリンクは GitHub で引き続き読める形を保つ。

**本文とナビゲーション**は `queryCollection` と `ContentRenderer` を使い、Frontmatter の title → 最初の H1 → ファイル名の順で決める。レイアウトの H1 と本文を二重表示しない。`queryCollectionNavigation` から得た階層に残す Vue ページを統合し、表示順・パンくず・前後移動・件数を共通化する。目次は Markdown 見出しを既存の `id, title, level` に合わせ、Vue の DOM 監視も残す。

**検索**は [queryCollectionSearchSections](https://content.nuxt.com/docs/advanced/fulltext-search) の本文・見出しと Vue のメタデータを統合する。検索除外を適用し、日本語部分一致と要件 ID を現行の正規化・全語一致で評価する。追加ライブラリの要否は、精度、初回転送量、検索応答を比較してから決める。

## 4. 静的配信の判断

**No.3 では `ssr: false` と `nuxt generate` を継続する。** Nuxt 4.7.1・Nitro 2.14.0・Nuxt Content 3.17.1 の組み合わせで、記事 URL ごとの HTML と、静的配信だけで使える検索・遷移を確認した。[検証記録](tasks.md) · [配信手順](../../../README.md#静的配信)

| 方式 | 本文を描画する場所 | 判断 |
| --- | --- | --- |
| 静的 SPA（採用） | ブラウザで JavaScript と [SQLite WASM](https://content.nuxt.com/docs/deploy/static) を使う | HTML はアプリの入口。既存のブラウザ依存処理を維持でき、配信先で URL ごとのサーバー処理を要しない。 |
| [SSG](https://nuxt.com/docs/4.x/getting-started/prerendering) | `ssr: true` でビルド時に本文も HTML 化する | 静的配信が可能。初期 HTML に本文が必要になった場合の候補。今回の要件は SPA で満たすため切替試験は行っていない。 |
| リクエストごとの SSR | 配信サーバーで都度描画する | 常時サーバーを要するため採用しない。 |

### 生成と読込の流れ

1. [公開一覧](../../../lib/content-inventory.mjs)の `file` で [Collection](../../../content.config.ts) の取込対象を限定し、`to` を [prerender.routes](../../../nuxt.config.ts) に渡す。Nuxt が既存の固定ルートを列挙し、動的ルートには全掲載記事を追加する。SSR 無効時はリンクのクロールに依存しない。ビルダー変更時は同じ出力が得られるか[生成物テスト](../../../tests/static/output.test.mjs)を再実行する。
2. [記事ページ](../../../pages/docs/%5B...slug%5D.vue)は No.3 では原本の `stem`、No.4 からは公開 URL に合わせた `path` で本文を取得する。ブラウザが初回の記事表示時に同一サイトから SQLite WASM と `__nuxt_content/docs/sql_dump.txt` を取得する。WebAssembly が無効なら原本を案内する。未知のパスは 404 とする。
3. 3.17.1 の既定変換では `../03_design/機能一覧.md` のファイル名が欠落した。[remark プラグイン](../../../lib/content-links.mjs)を `content.build.markdown` で登録し、変換前に原本基準で解決する。掲載資料はサイト内 URL、その他の相対参照は GitHub のファイルかディレクトリへ振り分ける。原本の相対リンクは維持する。
4. TOP と検索は同じ公開一覧を使う。既存のタイトル・カテゴリ・説明・パス検索はブラウザだけで完結し、原本パスも検索できる。No.9 の本文検索は別途検証する。Vue の前後移動は既存の並びを維持し、Markdown の前後リンクは No.14 で追加する。

### SSR を再検討する場合

- SSR を使う場合、[レイアウト](../../../components/AppNavigationLayout.vue) と [エラー画面](../../../error.vue) の setup で直接実行する `readTheme(window)` が障害になる。サーバーと初回描画を同じ既定値にそろえ、OS と localStorage の反映はマウント後に行う。DOMPurify 非対応時の空文字、目次の Observer、検索・スクロールのイベント、Mermaid のクライアント限定描画も確認する。
- [Vuetify の SSR 注意事項](https://nuxt.vuetifyjs.com/guide/features/ssr.html)にある Sass 変数とスタイル埋込みは、手元のモジュール 0.19.5 で SSR かつ styles がオブジェクトの場合に `features.inlineStyles` を無効化する。実際の出力と両テーマを確認し、先回りで設定を変えない。

## 5. テスト・CI と切り戻し

| 既存の参照先 | 影響と後続の確認 |
| --- | --- |
| [navigation.test.mjs](../../../tests/navigation.test.mjs) | No.3 から動的ルートのパターンと実際の記事 URL を区別し、固定 84 件の維持、全掲載記事の一意性、リンク解決を別々に検証する。8 カード、GitHub の参照先、検索順位・全角・空結果・目次・テーマの条件を維持する。 |
| [設計書の転送](../../../tests/design-redirects.test.mjs)・[Mermaid](../../../tests/mermaid.test.mjs)・[favicon](../../../tests/favicon.test.mjs) | 旧 URL と設計書の対応、テーマ変更、古い結果の破棄、実寸、アイコンの検証を残し、Markdown 由来の図・失敗表示と静的配信を追加する。 |
| [db-mod.test.mjs](../../../tests/db-mod.test.mjs) | DDL・Flyway との対応に加えて `pages/wiki/dbMod/index.vue` のテンプレートと GitHub リンクを直接読む。原本へ集約する際も、実際の導線と規約の検証を継続する。 |
| [ha-api のテスト資材](../../../../ha-api/pom.xml)・[SQL 生成](../../../../ha-tools/db/const.py)・[設計資料の検出](../../../../ha-tools/scripts/codex/documentation.py) | 一般 API の OpenAPI は契約テストが読む。4 つの OpenAPI、DB.xlsx、SQL、設計書・計画の配置を変えない。新しい Content 用に移動・複製しない。 |
| [管理 UI の buildspec](../../../../ha-infra/ci/buildspec-ha-root-front-ci.yml)・[frontend.sh](../../../../ha-tools/scripts/verification/frontend.sh) | Node 24。[npm 検査](../../../../ha-tools/scripts/verification/security.py)は管理 UI と ha-docs の両方を扱う。インストールと通常のフロント検証は管理 UI 向け。[buildspec の定義](https://docs.aws.amazon.com/codebuild/latest/userguide/build-spec-ref.html)からは ha-docs のテスト・ビルド・生成の実行を確認できない。実環境のトリガー設定は未確認。 |
| [GitHub Actions](../../../../.github/workflows/security.yml) | npm 検査は定期・手動。ha-docs 単独の PR では起動しない。No.2 以降は ha-docs で `npm ci`、`npm test`、`npm run build`、`npm run generate` を明示的に実行する。CI に追加する場合は管理 UI の成果物から分離する。 |

依存変更時はルートで `python3 ha-tools/scripts/verification/security.py npm` を実行し、[配布判定](../../../verification.md#脆弱性検査)に従う。問題時は Content の設定・依存を一緒に戻し、Mermaid 経由の修正を保ったロックで再検査する。配信には直近の承認済み成果物一式を使い、異なる世代の HTML・JS・ダンプを混在させない。Phase 1 の[既存指摘](../1391/tasks.md)の修正結果は [No.2 の検査記録](tasks.md)に残す。
