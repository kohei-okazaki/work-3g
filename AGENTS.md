# リポジトリ共通ルール

## 作業の開始

- 新規実装・改修・リファクタリング前に [ARCHITECTURE.md](ARCHITECTURE.md) を確認し、責務・依存方向・制約を守る。構成変更時は同時に更新する。
- 複数モジュールの改修では実装前に計画と影響範囲を提示する。
- VS Code 等でルートから開始した場合も、対象ごとにルートから対象ディレクトリまでの未確認の指示を親から順に読む。
- 各階層では `AGENTS.override.md`、`AGENTS.md`、設定済みの代替名の順で最初の空でない1件を使う。具体的な指示は対象に近い階層を優先する。
- 共通ルールと安全制約は常に守る。下表から該当する規約だけを明示的に読み、複数領域ではすべての該当先を併用する。

## 作業別の参照先

| 作業 | 参照先 |
| --- | --- |
| 業務用語・クラス・変数・定数・パスの命名 | [業務用語と命名規約](.agents/guidelines/glossary.md) |
| Java 実装（Spring を含む） | [Java](.agents/guidelines/java.md) |
| Spring・Java の DI・Service 実装 | [Java](.agents/guidelines/java.md) と [Spring](.agents/guidelines/spring.md) |
| バッチ・JobSet・バッチ起動シェルの設計および実装 | [バッチ](.agents/guidelines/batch.md) |
| Python・Django・DRF・Python 製 Lambda 実装 | [Python](.agents/guidelines/python.md) |
| Vue.js・Nuxt 実装 | [Vue](.agents/guidelines/vue.md) |
| Dashboard・管理画面の追加、表示変更、削除 | [画面キャプチャと設計書の更新](ha-docs/README.md#画面キャプチャの自動取得) |
| Terraform | [Terraform](.agents/guidelines/terraform.md)。AWS 対象時は [AWS](.agents/guidelines/aws.md) も併用 |
| AWS の構築・変更・運用 | [AWS](.agents/guidelines/aws.md) |
| DB・MyBatis・Flyway・DB テスト | [DB 規約](.agents/guidelines/database.md) と該当する実装規約。ha-db の入口は [ha-db/AGENTS.md](ha-db/AGENTS.md) |
| 管理画面・管理 API | [管理画面](ha-root-front/AGENTS.md)・[管理 API](ha-root-api/AGENTS.md) のうち変更対象を参照 |
| Docker・Compose | [Docker](.agents/guidelines/docker.md) |
| 機能追加・仕様変更、設計書・仕様書の確認や変更 | [設計書管理](ha-docs/AGENTS.md) |
| MCP 対象の質問・調査・レビュー・変更等 | [MCP](.agents/guidelines/mcp.md) の該当領域と共通事項 |
| セキュリティレビュー | [security-review](.agents/skills/security-review/SKILL.md) と対象の規約 |

## 調査とツール

- Java の機能変更では [Spring の探索方針](.agents/guidelines/spring.md#ソースコード探索方針) と対象モジュールの README から実装・テストをたどる。
- 対象モジュールと関連依存先を優先し、全文を読む前に必要箇所を検索する。既存の設計書・実装例を活用し、不要な再読を避ける。
- ログ・出力は必要な範囲に絞り、生成物・ビルド成果物・キャッシュは必要時だけ調べる。
- 調査、設計確認、公式資料、テスト、静的解析、安全確認をコンテキスト節約のために省略しない。
- 有効な config.toml の MCP を優先し、実質的に関係する各領域で回答・コードや設定の変更前に対応ツールを最低1回呼び出し、結果を確認する。
- 無関係な MCP や同じ内容の再問い合わせを避ける。使い分け、利用不可時の対応と報告は上表の MCP 規約に従う。
- 適した Skill があれば利用し、共通ルールを守る。無関係な Skill は読み込まず、必要な手順だけを該当する SKILL.md で確認する。

## 設計と品質

- 機能の仕様は関連する要件・詳細設計で確認する。機能追加・仕様変更時は関連する設計書とテストを更新し、設計と実装の不整合は常に報告する。
- 依頼のない依存追加・バージョン変更は避け、既存の依存関係と版を維持する。
- 版を確認するときは [技術スタック](ARCHITECTURE.md#技術スタック) から各宣言・ロックをたどり、実行する OS で実版を確認する。更新時は採用結果を同表に反映し、[移行手順](ha-docs/content/04_plans/1439/migration.md)・検証手順と照合する。過去の検証値と採用候補を現行版に読み替えない。
- ソースコード、テスト、ビルド設定、CI、Terraform、テストが参照する API 契約の変更時は [code-change-verification](.agents/skills/code-change-verification/SKILL.md) を利用し、変更と影響範囲に応じて検証する。
- 可能な範囲で関連するコンパイル・ビルド・テスト・静的解析を行う。失敗は再現し、仕様と照合して原因を直し、関連範囲を再検証する。
- 例外の握りつぶし、無条件の成功、失敗テストの無効化・除外、不適切な期待値の変更やアサーションの削除を禁止する。
- 静的解析ルール、除外設定、既知指摘一覧、カバレッジ下限を通過目的で緩和しない。

## セキュリティ・データ保護

- npm、pip の依存宣言・ロック、Dockerfile、IaC を変更したら、[脆弱性検査手順](ha-docs/verification.md#脆弱性検査)の該当検査と通常の品質検証を実行する。AI レビューだけで完了にしない。
- Critical・High・重要度不明、検査異常は配布を止める。Medium は対応要否を判断し、Low も記録する。未修正の例外は理由・影響範囲・代替対策・再確認期限と承認者を記録し、検査結果を改変しない。
- 個人情報、健康情報、認証情報をログに出力しないこと。
- テストコードでは実在するユーザーの個人情報を使用しないこと。
- AWSのアクセスキー、DBパスワード、JWT署名鍵等をソースコードにハードコーディングしないこと。
- 認証・認可処理を無効化することで不具合を解消しないこと。
- 破壊的操作、本番への影響を伴う操作、AWS 環境への反映、データの削除・初期化には事前にユーザーの明示的な許可を得る。

## 完了報告

- 脆弱性検査では対象・ツール・重要度別件数・終了コード・レポート先、修正内容と再検査結果、残るリスク・例外期限を報告する。
- 完了報告には検証結果と未検証事項（理由・影響・残作業）を記載する。
- 利用した Skill と、該当する各領域の MCP 利用状況・確認内容を簡潔に報告する。
