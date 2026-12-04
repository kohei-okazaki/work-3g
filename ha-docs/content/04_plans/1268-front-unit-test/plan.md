# フロントエンド単体テスト導入計画

Node.js 24でVue 3.5.44、Nuxt 4.6.2、Vuetify 4.3.0、TypeScript 6.0.3、Vite 8.3.5を使用している。従来の `node --test` では日付変換と管理ユーザ作成を検証していた。作成画面はNuxtでSFCを読み込み、入力・ボタン操作・描画結果から同じ振る舞いを検証する。

| 変更対象 | 実装方針 |
| --- | --- |
| `ha-root/front/package.json`、`package-lock.json` | Vitest 5.0.5、Coverage V8 5.0.5、Nuxt Test Utils 4.3.4、Vue Test Utils 2.6.0、Happy DOM 21.0.4を追加する。Node.js 24および既存のNuxt・Vue・Viteがnpmの対応条件を満たすことを確認する。 |
| `ha-root/front/vitest.config.mjs`、`tests/` | Node環境は日付ユーティリティとタイムゾーン境界を検証する。Nuxt環境はVuetifyと認証プラグインを使い、ユーザ作成・ログイン・ルート保護・問い合わせの権限とページ切り替えを検証する。APIはAxiosのテスト用アダプターで置き換える。 |
| `ha-root/front/.gitignore`、`README.md` | 生成物を除外し、実行方法と出力先を記載する。 |
| `ha-infra/ci/buildspec-ha-root-front-ci.yml` | typecheckに続けてカバレッジ付きテストを単発実行し、JUnitとCoberturaを別々のレポートグループに取り込む。AWS上のレポート登録にはCodeBuildのサービスロールに対応する権限が必要となる。 |
| `AGENTS.md` | Vue/Nuxtのソース変更時に関連単体テストを更新し、型チェックと単体テストを実行するルールを追加する。 |

APIとの入出力は [Root API OpenAPI](../../03_design/05_rootapi/openapi.yaml) とログイン、管理者サイトユーザ登録・取得、問い合わせ一覧の設計を参照する。登録フォームは必須入力を確認し、パスワード一致などAPI側の検証結果を表示する。問い合わせ一覧は画面の1始まりとAPIの0始まりを変換する。既存のVueコンポーネントの入力・出力を維持する。

検証は [受入条件](spec.md) に基づいてローカルで行う。CIと同じコマンドを実行し、YAMLで指定した位置と実際のレポートの位置を照合する。意図的に失敗する一時テストで終了コードとJUnit出力を確認する。
