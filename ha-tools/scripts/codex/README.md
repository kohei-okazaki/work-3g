# Codex Hooks の使い方

ローカルで検証の実行漏れや検証後の再編集を見つけ、設計書や進捗の確認を促す。既定では警告だけを表示する。通常のターンでは追加メッセージを返さない。ビルドやテストは作業者が [品質検証手順](../../../ha-docs/verification.md) に従って実行する。

## 初回設定と停止

1. Git と Python 3 を用意する。動作確認環境は Windows 11 の Python 3.15、Ubuntu WSL2 の Python 3.12。CLI は VS Code 拡張同梱の 0.179.0。Windows では `python`、WSL2 では `python3` が必要。検証対象のツール・仮想環境は別途用意する。
2. 信頼済みのリポジトリで Codex CLI の `/hooks` を開く。[プロジェクト定義](../../../.codex/hooks.json) と実行先の Python をレビューし、プロジェクト由来の UserPromptSubmit、PostToolUse、Stop をそれぞれ信頼する。未確認の定義は実行されない。定義の変更時は再確認する。個人の config.toml への追加は不要。[公式の信頼手順](https://learn.chatgpt.com/docs/hooks#review-and-trust-hooks)
3. VS Code では対象リポジトリを開き、拡張と同じ OS・設定先を使う CLI で確認する。Windows 側の拡張と WSL 側の CLI では実行環境や信頼設定が異なり得る。設定後は新しいローカルセッションで下記の動作を確認する。クラウド実行は対象外。
4. 停止時は `/hooks` からこの 3 件を無効にしてセッションを開き直す。再開時も同じ画面を使う。組織ポリシーで無効な場合は管理者の設定に従う。信頼を省略するオプションや権限緩和は不要。

### Windows で CLI が起動しない場合

PowerShell で `codex` が見つからない場合は、VS Code 拡張のインストール先で使用中の版の `codex.exe` を確認する。同梱版の起動時に `this CLI has no complete local package` と表示された場合は、リポジトリルートから次のように共有バックグラウンドサーバーを使わずに起動できる。パスは確認環境の例なので拡張のバージョンと CPU に合わせる。

```powershell
& "$HOME\.vscode\extensions\openai.chatgpt-26.1215.61830-win32-x64\bin\windows-x86_64\codex.exe" --no-daemon
```

起動時に `Hooks need review` が表示されたら `Review hooks` からも確認できる。設定元がこのリポジトリの `.codex/hooks.json` であることと、各定義の実行内容を確認する。

## 配置と実行の流れ

| ファイル | 役割 |
| --- | --- |
| [hooks.json](../../../.codex/hooks.json) | イベント、OS 別起動コマンド、各 2 秒のタイムアウトを定義する。 |
| [hooks.py](hooks.py) | 入力の受付、セッションと呼出しの照合、終了時の通知と継続回数の制御。 |
| [verification.py](verification.py) | 変更対象と検証範囲、Git 差分の識別、検証記録、成果物の確認。 |
| [documentation.py](documentation.py) | 公開仕様に関係する宣言や項目の変化、関連する資料、明示された計画を確認する。 |
| [common.sh](../verification/common.sh) と各検証入口 | 既存の品質検証を実行する。対象セッションがある場合に限り開始・終了を記録する。 |
| [check.sh](check.sh) | 作業者が指定した追加検証を既存のコマンドに渡す。Hook からは起動しない。 |
| [test_hooks.py](test_hooks.py)・[test_record.py](test_record.py)・[test_flow.py](test_flow.py) | 一時 Git リポジトリ、架空のイベント・成果物、Bash 入口による回帰試験。 |

- **UserPromptSubmit** でブランチ、HEAD、変更済みファイルの内容識別値を控える。Git の未追跡も含め、移動は削除と追加で扱う。既存差分だけの調査、文書の文言修正だけならビルドを要求しない。
- **PostToolUse** は [公式の matcher](https://learn.chatgpt.com/docs/hooks#tool-coverage) で Bash に限定する。コマンド文字列を照合せず、セッション・ターン・ツール呼出しが一致する完了記録に確認を付ける。シェル名でしか絞れないため、検証以外のシェル操作でも起動する。途中の非同期結果は成功にしない。
- **Stop** は今回の変更で必要な対象をまとめる。検証対象には着手前の差分も含め、検証開始・終了・判定時の入力を比較する。別セッション、別ブランチ、別 HEAD の成功は採用しない。未実行、失敗、中断、実行中、環境不足、判定不能、再検証を区別する。回答文で合否は変わらない。
- 画面・API・移行・バッチ等の宣言や項目から設計確認を案内する。計画を確認するには依頼中に `#1368` や `ha-docs/content/04_plans/1368/` のように 1 件を明示する。実質的な仕様差分や受入条件の整合性は人と Codex が判断する。資料の自動修正はしない。

[共通ルール](../../../AGENTS.md) と [Skills](../../../.agents/skills/) が検証範囲・例外の判断、[Rules](../../../.codex/rules/) がコマンドの制御を担当する。Hook は外部サービス、Codex、MCP を呼び出さず、CI の判定や承認手順を変更しない。

## 検証の実行

Codex が同じセッション内のシェルで実行した [標準入口](../verification/) を照合する。Java は対象モジュールと共通層の ArchUnit、Checkstyle、SpotBugs、JaCoCo の出力も確認する。Python と管理 UI は対象ごとの工程とレポート、Terraform は各スタックの検証スクリプトと子モジュールの TFLint の完了を確認する。既存の品質基準は各入口にある。

追加検証はリポジトリルートから `bash ha-tools/scripts/codex/check.sh <対象>` を明示して実行できる。直接実行済みの検証を記録のためだけに繰り返さない。

| 対象 | 実行内容 |
| --- | --- |
| `hooks`、`scripts` | Hook の unittest、既存検証入口の test.sh |
| `contract`、`mysql` | 一般 API の契約テスト、専用 MySQL の結合テスト |
| `playwright`、`front-e2e` | Dashboard、管理画面の E2E |
| `audit-npm`、`audit-python`、`audit-tools`、`audit-iac` | [脆弱性検査](../../../ha-docs/verification.md#脆弱性検査)。ネットワークと専用の前提環境が必要 |

Windows から WSL2 の Bash を使うときは、Codex のシェル呼出し内で次のように変数名を一時指定する。識別子そのものはコピー・表示しない。WSL 内で直接 Codex を実行する場合、この指定は不要。

```powershell
$env:WSLENV = "CODEX_THREAD_ID:CODEX_TOOL_CALL_ID:" + $env:WSLENV
wsl bash ha-tools/scripts/verification/java.sh ha-api
```

## 警告と作業継続

- 既定は `warn`。継続を試す場合だけ、起動元で PowerShell は `$env:WORK3G_HOOK_MODE = "continue"`、Bash は `WORK3G_HOOK_MODE=continue codex` とする。拡張では起動プロセスの環境を確認する。未設定または `warn` に戻して再起動すれば警告のみになる。
- 継続対象は明確な未実行・再検証に限定する。Stop が継続を促すのは最大 1 回。失敗、判定不能、設計確認だけでは継続しない。「検証不要」「テストは不要」などの明示を検出した場合も未検証のまま扱う。表現の判定には限界があるため、継続させたくないときは警告設定を使う。
- 警告がなくても完了を保証しない。任意の単体コマンド、別ターミナル、Docker イメージのタグ別監査、CI 定義自体の妥当性など自動照合できないものは実際の終了コードとレポートを確認する。

## 保存とトラブルシューティング

- Git 管理外の `target/codex-hooks-v1/<セッションの識別値>/` に開始状態、処理済み状態、実行ごとの JSON を原子的に保存する。対象、時刻、終了コード、入力識別値、成果物の相対パターン等を含む。プロンプト・会話・コマンド・ログ・ソースの本文は保存しない。作業ツリーごとに独立する。保存期限は 7 日を目安に開始時に整理し、128 セッション、各 256 件を上限とする。
- 結果が欠ける場合は同じ OS、作業ツリー、セッションで 3 定義を信頼したか、Python が起動するか、状態領域に書き込めるかを確認する。CODEX_THREAD_ID と CODEX_TOOL_CALL_ID が届かないと照合できない。状態の消失・破損時は次のターンで正常に記録できるか確認する。
- 大きな差分、遅い Git、同一作業ツリーの並行編集で判定不能や誤通知が起こり得る。入力は 4 MiB、変更候補は 3,000 件・計 64 MiB まで。WSL の Windows ドライブでは利用可能なら git.exe を使う。遅い場合は検証を手動で確認し、必要に応じて 3 定義を停止する。
- 設定変更後は `bash ha-tools/scripts/codex/check.sh hooks` と `bash ha-tools/scripts/codex/check.sh scripts` を実施する。新規のローカルセッションで調査だけなら無通知、テスト対象の変更で未実行の表示、対応する検証完了後は警告解消、再編集後は再検証の表示を確認する。CLI と VS Code で無効時にも既存の検証コマンドが動くことを確認する。
