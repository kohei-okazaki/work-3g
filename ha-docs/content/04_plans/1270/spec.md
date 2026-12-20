# Issue #1270 管理サイトの分割とローカル環境の統合

[Issue #1270](https://github.com/kohei-okazaki/work-3g/issues/1270) の対象は `feature/version1.0.0`。管理画面と管理 API を独立して検証・配布できるようにし、ローカル環境の入口を開発支援ツールに集約する。[管理機能の要件](../../01_requirements/05_root/要件定義書.md) と [API 契約](../../03_design/05_rootapi/openapi.yaml) は維持する。

| 受入条件 | 確認方法 |
| --- | --- |
| AC-01 管理画面の独立 | `ha-root-front` 単体の npm ci、lint、型チェック、単体テストとカバレッジ、local・dev ビルド、静的生成が成功する。 |
| AC-02 管理 API の独立 | Maven 全体と `:ha-root-api -am` の clean verify、既存の品質判定と ArchUnit が成功する。管理画面は Maven に含めない。 |
| AC-03 ローカル環境の互換性 | Compose のサービス・公開ポート・既存ボリュームを維持し、ビルド、起動、管理画面のログイン・API 通信・ログアウト、Dashboard と API、DB 接続、停止を確認する。 |
| AC-04 配布経路の互換性 | CI レポートと CD 成果物を新しいパスから収集でき、Terraform の静的検証が成功する。 |
| AC-05 参照と作業手順の整合 | 旧プロジェクトの追跡ファイルと不要な参照がなく、開発指示・設計資料・検証コマンドが新しい配置を指す。 |

Java のパッケージ、業務処理、認証・認可、DB、外部 URL、依存バージョン、品質基準は変更しない。AWS への反映、既存データの削除・初期化は行わない。
