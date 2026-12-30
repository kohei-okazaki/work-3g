---
name: code-change-verification
description: work-3g のソース、テスト、ビルド設定、CI、Terraform、テストが参照する API 契約の変更時に影響範囲を判断し、品質検証を実行して結果を報告する。設計書の文言修正だけなら対象外。
---

# 変更後の品質検証

## 範囲を決める

1. リポジトリルートで `git status --short`、`git diff --name-status HEAD` を確認する。PR は比較先との `git diff --name-status <base>...HEAD` も見る。未追跡、削除、移動前のパス、着手前からある他者の差分を区別する。
2. [依存方向と通信](../../../ARCHITECTURE.md)、実際の POM、呼び出し元、契約、テスト資材から影響を追う。複数の変更は対象の和を取り、同じ検証を繰り返さない。ビルド設定・共通ライブラリは全利用先に広げる。範囲不明なら全体を実行する。
3. 以下はルートで `v=ha-tools/scripts/verification` を設定した Bash の例。前提・出力先は[品質検証手順](../../../ha-docs/verification.md)を参照する。

| 変更と影響 | 実行 |
| --- | --- |
| Java アプリ | `bash "$v/java.sh" ha-api`。複数は空白区切りで一括指定。依存先も検証する |
| ha-common、ha-db、ha-business、親 POM、Java 共通設定 | `bash "$v/java.sh" --all` で依存元を含める |
| Track、計算 API | [対象別の venv](../../../ha-docs/verification.md#準備) で `bash "$v/python.sh" ha_track` と `bash "$v/python.sh" ha-calc-api` の該当分。共通変更は両方 |
| ha-root-front | `bash "$v/frontend.sh"`。管理 API の契約変更では Java と双方を検証する |
| Terraform | `bash "$v/terraform.sh" 01_applications` または `02_analytics`。出力の受け渡しや共通変更は `--all` |
| 共通検証基盤、影響不明、全体確認 | `bash "$v/all.sh"` は同一 Python で両 API を実行する。採用版での全体確認は Java・管理 UI・Terraform と上記 Python 2環境を個別実行する。スクリプト変更時は `bash "$v/test.sh"` も実行する |
| HA Docs の掲載範囲・検索・表示 | [単体テスト・静的生成・生成物検査](../../../ha-docs/README.md#build-setup) と変更した URL の直接表示・検索を確認する |
| 文書のみ | リンク・記述と実装の整合、必要な表示確認に絞る。テストが読む OpenAPI 等は契約変更として扱う |

## 追加検証と判定

- Dashboard・管理画面の表示に影響がある場合は[対象設定とシナリオ](../../../ha-docs/README.md#画面キャプチャの自動取得)を照合し、対象を絞って両端末の取得・比較と HA Docs の検査を行う。実行できない場合は対象・理由・残作業を報告する。非表示部分の変更だけで一律に全画面を取得しない。

- [Codex Hooks](../../../ha-tools/scripts/codex/README.md) の利用時は、[検証対象の分類](../../../ha-tools/scripts/codex/verification.py) と実際の影響範囲を照合する。検証前に同一対象を実行済みか確認し、追加検証は必要な分だけ行う。記録の欠落と検証失敗を区別し、警告の有無だけで合否を決めない。

- 依存宣言・ロック、Dockerfile、IaC の変更時は[脆弱性検査](../../../ha-docs/verification.md#脆弱性検査)を追加する。Vue は `security.py npm`、Python は各 venv で `audit-python.sh ha_track`、`audit-python.sh ha-calc-api`、補助ツールは `audit-python.sh tools`、イメージはビルド後の `security.py image`、IaC は `security.py iac`。Dashboard は既存 Java 検証の npm 監査と重ねない。
- 検査基盤の変更時は `test.sh` と実検査で対象、終了コード、レポートと配布停止を確認する。未実行・通信障害と検出 0 件を区別し、重要度別件数・対応・再検査結果を報告する。影響判断・例外の妥当性は [security-review](../security-review/SKILL.md) と連携する。
- Java の依存・配置を変更した場合は、標準検証の Surefire レポートで対象モジュールの `*ArchitectureTest` が実行されたことを確認する。
- 不具合は再現入力・前提・期待結果を回帰テストに残し、修正前の失敗と修正後の成功を確認する。Nuxt ソース変更時は関連単体テストを追加・更新する。API・画面契約は正常、境界、異常、エラー時に書き込み・送信がないことも検証する。
- 標準検証に含まれない結合・E2E・セキュリティテストも影響に応じて実行する。[結合テスト手順](../../../ha-docs/content/04_plans/1275-phase2/plan.md)を参照し、DB やブラウザーでの再現に必要なテストを省略しない。対象外のツールやサービスも固有の検証を補う。
- 終了コード、件数・スキップ、解析結果、カバレッジと対象レポートを確認する。失敗は該当ステップを `--verbose` とレポートで切り分け、仕様に照らして実装・テスト・環境の原因を修正し、失敗分と関連範囲を再実行する。カバレッジ不足には未検証の振る舞いのテストを追加する。
- 新規指摘はコードで直す。解消した既知指摘・ESLint 抑制は一覧から除き、レビューで解消箇所を示す。下限変更には同条件の実測値を提示する。
- MyBatis 変更時は [DB 規約](../../guidelines/database.md#テスト品質検証) で検証項目を決める。Mapper と XML、呼び出し元、Batch の `queryId` を照合し、上表の Java 検証に [専用 MySQL の結合テスト](../../../ha-db/coverage.md#実行方法) を追加する。標準検証が除外する `integration` の実行件数とスキップを別に確認する。

## 完了条件

要件・設計・実装が一致し、必要なテストを追加・更新済みで、影響範囲の検証に新規エラーがなく既存ゲートを満たすこと。差分に依頼外の変更や秘密情報がないことを確認し、対象・実行内容・結果を報告する。未実行・失敗・確認待ちは**検証未完了**とし、理由、影響、代替確認、残作業を明記する。
