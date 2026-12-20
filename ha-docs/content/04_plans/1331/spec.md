# #1331 依存関係と配布イメージの脆弱性検査

[SYS-NFR-010](../../01_requirements/00_system/非機能要件.md) の継続検証に、[Issue #1331](https://github.com/kohei-okazaki/work-3g/issues/1331) のリリース判定を追加する。業務 API、アプリの依存バージョン、稼働中の AWS リソースは変更しない。

- AC-01 管理 UI とドキュメントの npm ロック、Track・計算 API・DB ツール・API テストの Python 依存を開発用・間接依存込みで検査する。Python はモジュール別に解決し、検出 ID を公開アドバイザリと照合する。
- AC-02 Terraform と CloudFormation の設定、Docker イメージの OS と言語パッケージを Trivy で検査する。配布するイメージは push 前に判定する。
- AC-03 Critical・High・不明は失敗、Medium・Low は警告。通信障害、出力欠落、検査異常も失敗とし、モジュール別レポートを残す。
- AC-04 CodeBuild の既存検証を維持し、週次・手動検査と全 npm・pip・Docker の Dependabot 更新確認を定義する。
- AC-05 通知、例外、修正後の再検査、AI レビューとの分担を明記する。外部設定と検査実績を区別する。
