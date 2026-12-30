# work-3g
健康管理アプリ  

## 01_構成図

[システム全体図](ARCHITECTURE.md#システム全体) と [Maven の依存関係](ARCHITECTURE.md#maven-モジュールの依存方向) を参照してください。

### 健康情報登録フロー（分割前の構成）
![healthinfo_flow](ha-tools/other_tools/png/healthinfo_flow.png)

## 02_環境構築手順

Windows 11 と WSL2（Ubuntu）で開発します。最初に [採用バージョンと管理元](ARCHITECTURE.md#技術スタック) を確認してください。

1. [開発環境の移行手順](ha-docs/content/04_plans/1439/migration.md) に沿って、作業する OS ごとに JDK・Maven、Python、Node.js・npm を準備します。Eclipse と VS Code の設定、既存環境の戻し方も記載しています。
2. [ローカル開発手順](ha-tools/docker/README.md) で Docker Desktop の WSL 連携と接続設定を確認します。既存 DB を使う場合はイメージの再ビルドとサービス起動を分けてください。
3. [品質検証](ha-docs/verification.md) から対象モジュールのビルド・テスト・監査を選びます。ドキュメントサイトは [HA Docs の起動と静的生成](ha-docs/README.md#build-setup) を参照してください。

## 03_Project構成
### ha-api  
健康管理のAPI。  
  - Java25
  - SpringBoot

### ha-calc-api
健康情報計算APIの実装・CloudFormation定義・ビルド・デプロイ処理を管理。
  - Python3.15
  - AWS Lambda
  - Amazon API Gateway

### ha-dashboard  
健康管理のダッシュボード。   
  - Java25
  - SpringBoot
  - thymeleaf

### ha-batch  
健康管理のBatch処理。   
  - Java25
  - SpringBatch

### ha-root-api
[管理者用 API](ha-root-api/README.md) は Java 25 と Spring Boot で構築し、Maven で検証します。

### ha-root-front
[管理者用画面](ha-root-front/README.md) は Nuxt と Vue.js を使用します。npm で個別にビルドし、ブラウザーから管理 API を呼び出します。

### ha-business  
以下のプロジェクトで共通的に使うbusinessロジックを定義。  
| プロジェクト名 |
| :---- |
| ha-api |
| ha-batch |
| ha-dashboard |
| ha-root-api |

### ha-db  
以下のMavenプロジェクトで共通的に使うTableに対応したEntityとMapperのみを定義。  
環境へのDB反映は本プロジェクトよりFlywayで行う。

V1.0.5 から一般ユーザと管理者のパスワードを BCrypt に統一する。旧 SHA-256 の保存値ではログインできない。一般利用者と管理者の登録情報を引き継がない環境で [切り替え・復旧手順](ha-docs/content/04_plans/1279/plan.md) を確認する。
| プロジェクト名 |
| :---- |
| ha-api |
| ha-batch |
| ha-business |
| ha-dashboard |
| ha-root-api |

### ha-common  
以下のMavenプロジェクトで共通的に使う共通処理を定義。  
| プロジェクト名 |
| :---- |
| ha-api |
| ha-batch |
| ha-business |
| ha-dashboard |
| ha-db |
| ha-root-api |

### ha-tools  
[ローカル開発環境](ha-tools/docker/README.md)、DB定義からのDDL/DML生成、API自動テスト、ローカル開発用の補助ツールを管理。

### ha-pom  
以下のプロジェクトで共通的に使う外部ライブラリを定義したpomプロジェクト。
| プロジェクト名 |
| :---- |
| ha-api |
| ha-batch |
| ha-business |
| ha-common |
| ha-dashboard |
| ha-db |
| ha-root-api |

### ha_track
健康情報蓄積用プロジェクト（サービス名：ha-track）。
  - Python3.14.11
  - Django rest framework

### ha-infra
[ha-infra](ha-infra/README.md) でAWSのTerraform定義とCI/CDのビルド仕様・デプロイスクリプトを管理。

### ha-docs  
API設計書・DB定義・AWSローカル検証資料とドキュメントサイトを管理。

## 04_AI 開発ルールの管理

[ルート AGENTS.md](AGENTS.md) の対応表から、作業に関係する規約だけを選ぶ。
たとえば管理画面だけなら [画面の指示](ha-root-front/AGENTS.md) と Vue 規約、DB 定義なら [DB の指示](ha-db/AGENTS.md) と DB 規約を使う。
設計書の文言修正は [設計書管理](ha-docs/AGENTS.md) を参照する。複数領域では参照先を合わせる。

### 読み込み範囲

Codex は開始時に個人設定を確認し、プロジェクトルートから作業ディレクトリまでの指示を順に組み合わせる。
同じ階層では空でない `AGENTS.override.md`、`AGENTS.md`、設定した代替名の順に最初の1件を使う。
プロジェクト指示の合計上限は既定で 32 KiB（`project_doc_max_bytes`）。
VS Code のエディターで開いたファイルと、Codex の作業ディレクトリは区別する。
たとえばルート開始で `ha-root-front/` を編集する場合、ルートの指示に従って `ha-root-front/` で指示の有無を確認し、Vue 規約を明示的に読む。
`.agents/guidelines/` のファイルやリンク先の自動読み込みは前提にしない。

変更後は新しいセッションで作業ディレクトリと参照した指示の一覧を確認する。
ルートと対象ディレクトリの両方から同じ作業を指定し、必要な規約が揃うか、設計書の文言修正に実装規約が混ざらないかを確認する。

### 追加・変更する場所

| 内容 | 管理先 |
| --- | --- |
| 全体の制約、安全、品質、報告 | ルート AGENTS.md |
| モジュール固有の制約 | 対象の AGENTS.md。新規モジュールでは固有の制約や参照先がある場合のみ追加する |
| 技術共通の規約 | [.agents/guidelines/](.agents/guidelines/) の該当ファイル。新設時はルートの対応表に追加する |
| MCP | [プロジェクト設定](.codex/config.toml) と有効な個人設定、実行可能なツールを [利用条件](.agents/guidelines/mcp.md) と照合し、対象・版・利用不可時の扱い・報告を更新する |
| 作業・検証手順 | [Skills](.agents/skills/) の SKILL.md。名前と説明で選択できるようにし、詳細は利用時に読む |
| 責務・依存関係 | [ARCHITECTURE.md](ARCHITECTURE.md) |
| 機械的な品質判定 | ha-tools/config 配下の Checkstyle・SpotBugs 設定や各 Python モジュールの ruff.toml 等 |
| サンドボックス外のコマンド実行制御 | [.codex/rules/](.codex/rules/) |
| 検証・設計書の確認漏れの通知 | [Codex Hooks](#codex-hooks) |

同じ規約の本文は一か所で管理し、他の場所からは参照する。変更時はリンク先と対象外の作業に規約が混入しないことを確認する。
公式資料は [AGENTS.md](https://developers.openai.com/codex/guides/agents-md/)、[IDE 拡張](https://developers.openai.com/codex/ide/features/)、[Skills](https://developers.openai.com/codex/skills/)、[Rules](https://developers.openai.com/codex/rules/) を参照。

### Codex Hooks

[プロジェクトの Hook 定義](.codex/hooks.json) は、変更内容に対応する検証結果と設計書の更新要否を確認する。初期設定では警告だけを返す。検証の実行と合否判定には引き続き [既存の検証手順](ha-docs/verification.md) を使う。

初回は [実行内容と信頼手順](ha-tools/scripts/codex/README.md) を確認し、Codex CLI の `/hooks` でプロジェクトの `UserPromptSubmit`、`PostToolUse`、`Stop` をレビューする。
