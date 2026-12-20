# #1324 Vue.js 外部ライブラリの脆弱性対応

2026-12-20 に [Issue #1324](https://github.com/kohei-okazaki/work-3g/issues/1324) の対象2サイトを Node.js 24.15.0、npm 11.12.1 で検証した。更新前は作業ブランチの `8bfb009eb` を基準とした。この時点でドキュメントサイトのロックファイルはすでに Nuxt 4.7.1、Vue 3.5.47、Vite 8.4.1 を指定していた。

## 監査結果

各ディレクトリで `npm audit --include=dev --include=optional --include=peer --json` を実行し、更新後は `npm ci` で再現してから再監査した。表の件数は npm の集計値で、公式勧告との照合結果は下記に分けて示す。

| 対象 | 依存数（前 → 後） | Critical | High | Moderate | Low | Info |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| [管理画面](../../../../ha-root/front/package-lock.json) | 745 → 747 | 1 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 |
| [ドキュメントサイト](../../../package-lock.json) | 714 → 714 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 |

## 公式勧告とロックファイルの照合

| 対象 | 管理画面（前 → 後） | ドキュメントサイト（前 → 後） | 確認内容 |
| --- | --- | --- | --- |
| [Vite と Rolldown](https://github.com/vitejs/vite/security/advisories/GHSA-p4f5-76q4-ffq7) | 8.3.5 → 8.4.4、1.2.15 → 1.5.1 | 8.4.1、1.3.4 を維持 | npm が検出した Critical。ネットワークに公開した開発サーバーでコード実行の恐れ。8.3 系の修正は Vite 8.3.7、Rolldown 1.2.17。 |
| [Axios](https://github.com/axios/axios/security/advisories/GHSA-96x6-9jq2-jqcp) | 1.20.0 → 1.22.0 | 依存なし | Node.js の HTTP アダプターに関する修正は 1.21.0。管理画面の通信はブラウザー側のプラグインで行う。 |
| [undici](https://github.com/nodejs/undici/security/advisories/GHSA-fgj4-8x8v-fqhm) | 8.12.3 → 8.14.1 | 8.14.0 → 8.14.1 | Nuxt が依存。リダイレクト時の TLS 証明書検証を修正。 |
| [Nuxt](https://github.com/nuxt/nuxt/security/advisories/GHSA-vrh2-cfcx-c3fg) | 4.6.4 → 4.7.1 | 4.7.1 を維持 | 4.7.0 でルート規則の適用漏れと[開発サーバーのビルド成果物公開](https://github.com/nuxt/nuxt/security/advisories/GHSA-h5xj-x893-p5f7)を修正。 |
| [Vue / @vue/shared](https://github.com/vuejs/core/security/advisories/GHSA-4vq7-jqv7-j374) | 3.5.44 → 3.5.48 | 3.5.47 → 3.5.48 | SSR におけるサービス拒否を 3.5.46 で修正。両サイトとも `ssr: false`。 |
| [node-forge](https://github.com/digitalbazaar/forge/blob/main/CHANGELOG.md#145---2026-12-13) | 1.4.4 → 1.4.5 | 1.4.4 → 1.4.5 | `listhen` 経由。証明書の名前制約の検証を修正。 |
| [seroval](https://github.com/lxsmnsyc/seroval/security/advisories/GHSA-hvvj-998m-q27w) | 1.8.5 → 1.9.4 | 1.8.5 → 1.9.4 | `@nuxt/vite-builder` 経由。デシリアライズ時の意図しない関数呼び出しを修正。 |

Nuxt の更新を優先し、ドキュメントサイトでは親が許容する範囲内で undici、node-forge、seroval を更新した。直接依存と `overrides` の追加、`npm audit fix --force` の使用はない。管理画面の `@nuxt/nitro-v3-server` は `~1.3.4` を要求するため、Vite 用とは別に Rolldown 1.3.4 を解決する。各版に対応する Windows・Linux x64 用バインディングもロックファイルで確認した。

### OSV の検出と残存リスク

両サイトの公開 npm パッケージ名と版の組を重複排除して [OSV](https://google.github.io/osv.dev/post-v1-querybatch/) に照会した。更新前は950組中5組、更新後は936組中2組が一致した。更新後の指摘は `nuxt` と `@nuxt/nitro-server` の 4.7.1 に対する以下の4件で、いずれも公式の影響範囲外だった。

- [エラー情報の公開](https://github.com/nuxt/nuxt/security/advisories/GHSA-96x6-fvhx-49hg)、[ルート規則の適用漏れ](https://github.com/nuxt/nuxt/security/advisories/GHSA-f3x9-2chm-73c8)、[アイランドのパス衝突](https://github.com/nuxt/nuxt/security/advisories/GHSA-hf59-9xwc-2g4p) は 4.6.4 で修正済み。ルート規則の[追加修正](https://github.com/nuxt/nuxt/security/advisories/GHSA-vrh2-cfcx-c3fg)も 4.7.0 に含まれる。
- [パスの大文字・小文字によるルート規則の適用漏れ](https://github.com/nuxt/nuxt/security/advisories/GHSA-vjh5-4x84-xrqp) は 4.6.2 で修正済み。

各 OSV レコードで 4 系の修正版を確認した。併記された 3 系の範囲には公式勧告の上限 `< 4.0.0` がなく、4.7.1 も一致する。今回の監査と勧告の照合で、更新後の依存に該当する未修正の脆弱性は確認されなかった。

## 開発サーバーと検証

- [管理画面](../../../../ha-root/front/nuxt.config.js) は全インターフェースでの待ち受けをやめ、ホスト未指定時は `127.0.0.1:8083` を使用する。[ドキュメントサイト](../../../package.json) も WSL での自動判定を避けて `127.0.0.1:8085` を指定した。両サイトで実際の待ち受けを確認した。
- [Compose](../../../../ha-build/docker/docker-compose.yml) はコンテナ内の `HOST=0.0.0.0` を維持し、ホスト側は `127.0.0.1:8083` に限定した。`docker compose config` で確認し、コンテナの起動・再作成は行っていない。同一 Docker ネットワーク内からは引き続き接続できる。管理画面のビルド済みプレビュー用 `start:local` と `start:dev` は従来どおり全インターフェースで待ち受けるため、信頼できるネットワークでのみ使用する。
- 管理画面は [標準検証](../../../../ha-tools/scripts/verification/frontend.sh) の ESLint、型チェック、Vitest 150件が成功し、スキップは0件。カバレッジはステートメント 80.32%、分岐 79.87%、関数 81.19%、行 80.05%。[設定テスト](../../../../ha-root/front/tests/unit/nuxtConfig.test.mjs)で解決できなくなった `@vue/devtools-core` の参照を検出し、事前バンドル対象から外した。模擬 API を使う Playwright 3件も成功した。
- ドキュメントサイトは `npm test` 13件が成功し、スキップは0件。専用の lint、型チェック、E2E スクリプトはない。
- 両サイトで Nuxt ビルドと静的生成に成功した。管理画面は local と dev で各12ルート、ドキュメントサイトは86ルートを生成した。dev の `API_BASE_URL` は検証用の `https://example.invalid/api/root/` を指定した。管理画面の local とドキュメントサイトでは、生成した HTML が直接参照する `/_nuxt/` 配下のファイルに欠落はなかった。外部通信を遮断した Chromium で開発版と静的生成物のログイン画面、ドキュメントの API ページへの遷移を確認した。
- ビルドにはチャンクサイズ、プラグイン処理時間、Windows での `cache-driver.mjs` の外部依存扱い、ドキュメントサイトのモジュール形式と非推奨 CSS 設定の警告が残る。実 API との結合、配布先での動作は検証対象外。
