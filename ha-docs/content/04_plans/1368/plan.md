# #1368 調査結果と実装計画

[仕様・受入条件](spec.md) · [進捗・試験表](tasks.md) · [Issue](https://github.com/kohei-okazaki/work-3g/issues/1368)

## Phase 0　調査時点の旧案との差

以下は実装前の調査と承認済み計画。採用した構成は末尾に、検証結果は [tasks.md](tasks.md) に記載する。

前回作成した [Hook 定義](../../../../.codex/hooks.json) と [Python 処理](../../../../ha-tools/scripts/codex/hooks.py) は調査時点で作業ツリーにあった。旧案の `UserPromptSubmit` と `Stop` はターン前後の Git 状態を比較し、最終回答の記述によって警告を省く。**検証を実行した証拠と、どの変更を検証したかの記録がない。** 例えばテスト後に再編集しても、回答に「一般 API テスト成功」と書けば検証警告が消え得る。サイズと更新時刻だけでは同値の再編集も取りこぼす。

既存の差分取得、通知の集約、OS 別の起動、隔離テストを再利用する。検証の合否を回答から推測する部分を置き換える。旧案の一時領域にはセッションをまたぐ件数上限がなく、ブランチ名、対象別の検証履歴、関連する作業計画、継続モードも未対応。

### 調査した責務と制約

| 確認先 | 今回の境界 |
| --- | --- |
| [AGENTS.md](../../../../AGENTS.md)、各モジュールと ha-tools/docker の指示、[guidelines](../../../../.agents/guidelines/)、[ARCHITECTURE.md](../../../../ARCHITECTURE.md) | 作業方針、領域別の制約、依存方向の根拠。ha-api の契約テスト、ha-db の専用 MySQL、Dashboard の Playwright などの個別条件を残す。 |
| [Skills](../../../../.agents/skills/) | code-change-verification が範囲と完了条件、specification-driven が計画・承認、security-review がリスク判断を担当する。spring-boot-development、python-development、terraform-development は各領域の実装と個別検証を扱う。 |
| [Rules](../../../../.codex/rules/)、[MCP 設定](../../../../.codex/config.toml) | Git、DB、AWS、Terraform の制限と、OpenAI、AWS、Context7、Spring、Docker、Terraform の 6 接続定義を維持。Hook で承認や外部照会を代行しない。 |
| [検証スクリプト](../../../../ha-tools/scripts/verification/)、[品質検証手順](../../../verification.md) | common.sh の run は終了コードを伝播し、診断を抽出する。all.sh は最初の失敗で止まる。成功した前段、失敗した段、未着手の後段を分ける。test.sh と監査用の入口はすべてが run を通るわけではない。 |
| [親 POM](../../../../ha-pom/pom.xml)、[JavaQualityGate](../../../../ha-tools/ci/JavaQualityGate.java) | ci-quality の JaCoCo と、既存の Checkstyle・SpotBugs 判定を活用する。しきい値・既知指摘の比較を Hook に再実装しない。 |
| [CodeBuild 定義](../../../../ha-infra/ci/)、[GitHub Actions](../../../../.github/workflows/security.yml) | Java は `--ci` で対象限定、Python と管理 UI は監査と標準検証を分離。Actions は検証スクリプト自身のテスト・各種監査を実行する。ローカルの記録処理は CI の前提にしない。 |
| [計画群](../)、[.gitignore](../../../../.gitignore) | 番号と作業名の両方があり、資料の揃い方も異なる。明示された計画のみ参照する。`target/codex-hooks/` が既に無視されることを git check-ignore で確認した。 |

関連する [#1268](https://github.com/kohei-okazaki/work-3g/issues/1268)、[#1291](https://github.com/kohei-okazaki/work-3g/issues/1291)、[#1308](https://github.com/kohei-okazaki/work-3g/issues/1308)、[#1322](https://github.com/kohei-okazaki/work-3g/issues/1322) の責務分離を引き継ぐ。

### OpenAI 公式仕様とローカル環境

[Hooks 公式仕様](https://learn.chatgpt.com/docs/hooks) と [リリース履歴](https://learn.chatgpt.com/docs/changelog) を確認。Windows 11、VS Code 拡張 26.1215.61830 同梱の Codex CLI 0.179.0 で `hooks` は stable・有効。Ubuntu は WSL2。app-server の [hooks/list](https://learn.chatgpt.com/docs/app-server#api-overview) はルートと ha-tools の両方で既存のプロジェクト定義 2 件のみを返した。いずれも信頼待ち。[IDE の案内](https://learn.chatgpt.com/docs/codex/ide) に Hooks 専用の信頼 UI の記載は見当たらない。拡張同梱バイナリの認識と、IDE で実際に発火・表示することは区別する。

- 信頼したプロジェクトの `.codex/hooks.json` に `hooks → イベント名 → matcher グループの配列 → hooks 配列` を置く。各ハンドラーに `type: "command"`、`command`、必要なら `commandWindows` と秒単位の `timeout` を指定。起動位置はセッションの cwd。ルートからの相対位置を解決し、config.toml に重ねて登録しない。
- 非管理 Hook は定義ごとに CLI の `/hooks` で確認・信頼する。新規・変更時は再確認。呼出し先のコードも確認する。[サンドボックスと承認](https://learn.chatgpt.com/docs/agent-approvals-security) はモデルの操作を制限する。Hook の信頼と個々の操作の承認は別であり、Hook コマンドにモデルと同じ隔離が及ぶと仮定しない。信頼の回避、PermissionRequest による承認の代行は行わない。
- 同一イベントに一致する複数のコマンドは並列起動するため、記載順や他の Hook の抑止に依存しない。既定は処理の完了を待つ。`async` は通知の到着が遅れ得るため判定には使わない。タイムアウトの既定は通常 600 秒、SessionEnd と Interrupt は 1 秒で上限 3 秒。今回の制限値と性能目標は分ける。
- [入力と出力](https://learn.chatgpt.com/docs/hooks#common-input-fields) は標準入力に JSON 1 件、標準出力にイベント別 JSON。共通入力は `session_id`、`cwd`、`hook_event_name`、`model`、`transcript_path` など。会話履歴は読まない。正常時は終了 0 と `{}`、通知時は 0 と `{"systemMessage":"…"}`。判定不能は明示し、Hook の正常終了と検証の合否を分離する。終了 2 は対応イベントでブロックや継続を指示するため使わない。その他の異常終了や時間切れから成功を推定しない。

| 公式イベント | 追加の入力・matcher | 出力と用途 |
| --- | --- | --- |
| UserPromptSubmit | turn_id、prompt。matcher 無効 | 共通出力、追加文脈、拒否が可能。開始状態だけを記録する。 |
| PreToolUse / PermissionRequest | ツール名で絞る。turn_id、tool_name、tool_input。前者は tool_use_id も含む | 前者は permissionDecision 等、後者は decision.behavior。今回は介入しない。 |
| PostToolUse | ツール名で絞る。turn_id、tool_use_id、tool_name、tool_input、tool_response | systemMessage や追加文脈等。結果は置換せず記録の照合に限定する。 |
| Stop / SubagentStop | turn_id、stop_hook_active、last_assistant_message。後者は agent_id 等も含む。Stop は matcher 無効、後者はエージェント種別 | 共通出力、decision と reason。主スレッドの Stop だけで通知する。 |
| SessionStart / SessionEnd | source / reason を照合 | 開始時は追加文脈を返せる。終了時は同期の助言のみ。両方とも不要。 |
| PreCompact / PostCompact | turn_id、trigger を受け、trigger を照合 | 共通出力。圧縮の前後では検証しない。 |
| SubagentStart / Interrupt | 前者は agent_type で照合し agent_id 等を受ける。後者は turn_id、matcher 無効 | 前者は追加文脈、後者は任意の警告。中断を妨げない。 |
| PreModelRequest / PostModelRequest | turn_id、後者に status、error、token_usage 等。matcher 無効 | 診断専用。モデル呼出しの監視は行わない。 |

## Phase 1　承認済みの実装計画

### 検証記録の流れ

1. **UserPromptSubmit** で Git ルート、worktree、ブランチ、HEAD、セッション、ターンを区別し、ステージ済み・未ステージ・未追跡の開始状態を保存する。NUL 区切りで移動前後を扱う。対象の作業計画が明示された場合だけ対応を記録する。既存差分のみで検証を要求しない。
2. **既存の検証入口** で、対象の Hook セッションに対応する場合だけ、実行単位ごとに開始と完了を機械可読形式で記録する。共通の run と各入口が既に持つ対象情報を使う。開始前・完了後の識別値、実際の終了コード、必要な工程・レポートの有無を記録する。入口の終了コード、標準出力、ログ抽出、CI の挙動を維持する。記録失敗時に検証を成功にも失敗にも書き換えない。
3. **PostToolUse** は候補を `^Bash$` に絞り、実行 ID に対応する記録だけを照合する。[matcher とツールの範囲](https://learn.chatgpt.com/docs/hooks#tool-coverage) ではコマンド本文を絞れない。非ゼロ終了でも発火し、非同期実行の終了は後の write_stdin で届く場合がある。tool_response の完了情報が不明なら未確定とし、文字列や最後のシェル終了コードで個別工程を合格にしない。無関係なシェル呼出しの起動費を計測し、負担が大きければ Issue No.3 の許容する入口記録と Stop の直接照合に絞る。双方で同じ処理を二重に走らせない。
4. **Stop** で当該ターンの実変更から必要範囲を求め、同じ入力に対する結果を照合する。途中失敗時は完了済み範囲を保持し、実行中、未着手、失敗、再変更を分ける。重複や順不同の結果は開始順と実行 ID で扱う。欠落・破損・対象不明の記録は成功に数えない。手動の任意コマンドを確実に照合できない場合は判定不能とし、再実行を強制しない。

**識別子の検証が先決。** [0.179.0 の環境変数定義](https://github.com/openai/codex/blob/rust-v0.179.0/codex-rs/protocol/src/shell_environment.rs) とローカルの変数名を照合した。Windows では CODEX_THREAD_ID と CODEX_TOOL_CALL_ID が存在し、通常の WSL 起動では両方とも欠落した。プロセス限定の WSLENV で名前の引継ぎは確認した。Hook の session_id・tool_use_id との一致は未確認。Phase 2 で CLI・IDE・WSL ごとに照合し、環境変数だけを信頼しない。一意に結べなければ判定不能とし、最新ファイルや時刻から推測しない。グローバル設定は変えない。

### 検証範囲と鮮度

[検証 Skill](../../../../.agents/skills/code-change-verification/SKILL.md) には影響判断と例外を残す。機械的なパス分類は既存の分類を整理した Python の一か所を記録・照合・テストで共有する。Skill から対応表と試験を参照し、手順書の Markdown を毎回解析しない。

| 対象 | 照合する範囲 |
| --- | --- |
| ha-api、ha-dashboard、ha-batch、ha-root-api | java.sh の対象と依存先。JUnit、対象の ArchUnit、JaCoCo、Checkstyle、SpotBugs の実行根拠を確認。Dashboard 同梱の検査は重複させず、必要時に画面 E2E を別枠にする。 |
| ha-common、ha-db、ha-business、ha-pom | Java 全利用先。Mapper 等は必要な専用 DB 結合検証を追加。通常の Java 検証から外れる integration を合格扱いしない。 |
| ha_track、ha-calc-api、ha-root-front、Terraform | python.sh の対象別チェック、frontend.sh の lint・型・テスト、terraform.sh の対象スタック。共通変更は対象の和を取る。 |
| 検証基盤、API 契約、セキュリティ | 共通入口の変更は test.sh と影響する実検証。一般 API は契約テスト、管理 API は管理 UI も対象。追加の監査・結合・E2E は既存手順に対応した記録だけを認める。 |

変更候補だけの内容識別値を Git の基準コミットと組み合わせる。削除、パス、ファイル種別、実際に検証した作業ツリーの内容、共通設定と関連契約を含める。ステージ操作のみなら失効させない。除外された生成物や無関係なモジュールは読まない。検証後の再編集は該当範囲だけ失効させる。並行編集の作業者や検証中に変更して元に戻した経緯は前後比較だけでは保証できない。

### 設計・計画と継続制御

- パスで候補を絞り、公開ルート・入出力・DDL・画面項目・ジョブ設定・インフラ定義・依存関係・用語等の実質差分と対応資料を照合する。コメント・整形だけと確認できる差分は除く。一般的な内部変更から仕様変更を断定しない。
- 対応先は API 詳細と OpenAPI、DB 定義と移行、画面・バッチ詳細、運用資料、ARCHITECTURE.md、用語集・ガイドライン、要件と追跡表。明示された Issue 番号や作業名が既存計画に一意に対応する場合だけ、spec・plan・tasks の進捗、未完了、結果の有無を確認する。意味上の整合性はレビューを促す。自動編集しない。
- 既定は `warn`。提案するプロジェクト固有の切替はプロセス環境変数 `WORK3G_HOOK_MODE=continue`。未設定・未知値は警告のみ。公式設定に独自キーを追加しない。明確な未実行・再検証必要に限り、[Stop](https://learn.chatgpt.com/docs/hooks#stop) の `{"decision":"block","reason":"…"}` を最大 1 回返す。自動で新しいプロンプトが生じるため、stop_hook_active、元の作業と不足項目の識別値、継続済み記録を併用し、turn_id が変わっても再要求しない。
- 失敗の継続、環境不足、取消、判定不能、設計確認では自動継続しない。明示的な検証不要は未検証のままにする。省略指示を機械的に識別できない場合も安全側で警告だけにする。外部入力を reason に転載しない。

### 保存・互換性・変更対象

- `target/codex-hooks/` 配下に開始状態と検証記録を分離。作業ツリー、セッション、実行ごとの識別値を使う。開始・完了日時、対象、種別、内容識別値、終了コード、状態、必要な相対レポート位置だけを保存する。同じディレクトリ内で一時ファイルから原子的に置換し、並列実行で共通ファイルに追記しない。完了済みの古い記録に保存期限と件数上限を設け、作業中の記録を保護する。
- 入力の型・長さ・許可値、保存先の包含とシンボリックリンクを確認。秘密情報、.env、任意の引数やログを取り込まない。状態の消失・破損・容量超過は判定不能とし、次の正常な開始時に復旧する。Maven clean や作業ツリー切替でも過去の成功を流用しない。
- **承認後の変更候補** は `.codex/hooks.json`、既存の `ha-tools/scripts/codex/` の処理・テストと専用 README、`ha-tools/scripts/verification/` の共通処理・必要な入口とテスト。Issue の hooks/ は構成例なので、既存の codex/ を残し、記録と範囲判定など独立して再利用する部分だけを分ける。
- 恒久資料はルート README、ARCHITECTURE.md、ha-docs/verification.md、関連する 2 Skills を必要な範囲で更新する。AGENTS.md は必要時のみ短い参照を加える。専用 README に OS・CLI・IDE 別の導入、信頼、停止、切替、記録、障害対応、設定変更後の確認を集約する。Rules、グローバル設定、依存、CI 定義は維持する。
- 問題時は CLI の `/hooks` で当該プロジェクトの定義だけを停止し、従来の検証コマンドで継続する。自動記録の有無で既存の合否・レポート・配布停止条件が変わらないことを比較する。

## Phase 2〜8　採用した構成

- [設定](../../../../.codex/hooks.json) と [処理](../../../../ha-tools/scripts/codex/hooks.py) を両方更新した。3 イベントを同期実行し、各タイムアウトを 2 秒に設定した。PostToolUse では Bash の完了記録に照合済みの印を付ける。識別子が結び付かない成功は採用しない。実クライアントでの信頼後の確認は残る。
- [検証記録](../../../../ha-tools/scripts/codex/verification.py) は既存入口で対象を確定し、共通の run で失敗、各入口で完了を記録する。追加検証だけを [check.sh](../../../../ha-tools/scripts/codex/check.sh) から明示的に実行できる。CI の定義、検証基準、Rules、MCP、AGENTS.md は維持した。
- 旧形式と分け、Git 管理外の `target/codex-hooks-v1/` に保存する。Windows ではサンドボックスと通常の実行プロセスが同じ状態を参照できるように、作業ツリーの ACL を継承する。旧領域は変更しない。
- [設計書・計画の確認](../../../../ha-tools/scripts/codex/documentation.py) は宣言等の変化に基づく助言に限定する。動作と限界、停止・復旧手順は [利用手順](../../../../ha-tools/scripts/codex/README.md) にまとめた。
