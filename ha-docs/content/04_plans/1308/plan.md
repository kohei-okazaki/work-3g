# #1308 実装方針と実測

1. 親 POM の verify、Python のサービス別設定、フロントの npm scripts、既存 Terraform 検証を再利用する。失敗時はそのステップで止め、標準出力・標準エラーの診断項目だけを保存する。
2. CodeBuild はビルドフェーズのみ差し替える。既存の環境変数、ランタイム、依存導入、キャッシュ、レポート収集は維持する。戻す場合は buildspec とスクリプトを同時に戻す。AWS の設定変更・デプロイは含めない。
3. [開発用 Skill](../../../../.agents/skills/code-change-verification/SKILL.md) に選択と完了条件、[恒久手順](../../../verification.md)に前提とレポートを集約する。#1275 の[検証記録](../1275-phase3/tasks.md)は保持する。

## 実測

Windows 11 の Git Bash で `CI=true`、同じ作業ツリー・導入済み依存を使い、各経路を1回ずつ計測した。Bash の time の経過秒と、標準出力・標準エラーを結合した行数を記録した。ダウンロードや他プロセスの影響を含み、差を恒常的な高速化やトークン削減率に換算しない。変更後のファイルは `ha-tools/scripts/verification/` 配下。

| 対象 | 変更前の実行 | 変更後の実行 | 秒（前 → 後） | 行（前 → 後） |
| --- | --- | --- | ---: | ---: |
| Java 25.0.2、Maven 3.9.11 | `mvn -B -ntp -f ha-pom/pom.xml -pl :ha-api -am clean verify -P local,ci-quality '-Dgroups=!integration'` | `bash java.sh ha-api` | 184.275 → 177.699 | 2,266 → 6 |
| Python 3.14.8 | 旧 buildspec の Ruff、Django check、Coverage run（Django・unittest）、report、xml | `bash python.sh --all` | 14.149 → 10.406 | 81 → 15 |
| Node.js 24.15.0 | 旧 buildspec の `npm --prefix ha-root/front run` で lint、typecheck、test:coverage（JUnit 出力付き） | `bash frontend.sh` | 48.215 → 43.908 | 231 → 5 |
| Terraform 1.17.3、AWS Provider 6.75.0 | 両 dev の隔離コピーで `terraform init -backend=false -input=false -no-color` と旧 `validate.sh` | `bash terraform.sh --all` | 50.567 → 53.038 | 64 → 2 |

比較元は `44bfec700` の [CI 定義](https://github.com/kohei-okazaki/work-3g/tree/44bfec700/ha-infra/ci) と Terraform の Skill。Java と管理 UI は従来の CI と同様に検証を1回にまとめた。旧 AGENTS の単独 Checkstyle・Vitest 追加分は計測に含まない。Terraform の変更前はコピー作成済みで、変更後はコピー作成・片付けと子モジュールの整形検査も含む。
