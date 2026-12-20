# 実装と導入

- 管理 UI と Python の CodeBuild に [共通検証](../../../../ha-tools/scripts/verification/) を追加する。Dashboard の既存 npm 監査は維持する。静的解析・テストのしきい値は変更しない。
- [#1288](https://github.com/kohei-okazaki/work-3g/issues/1288) と重なる Trivy 判定を共通化する。TFLint、認証回帰、動的テストは同 Issue の別作業とする。
- Python のサービスと補助ツールは週次検査で各実行版を使う。定期検査は GitHub の読み取り権限で動かし、AWS への接続やイメージ登録を行わない。実行時間と成果物保管量が増える。
- [運用手順](../../../verification.md) に従い、CodeBuild の対象パス・レポート権限と GitHub の通知設定を確認してから導入する。障害時は配布を保留し、原因を取り除いて同じリビジョンを再検査する。
- 判定境界・検査異常をスタブで再現し、実ツールの出力と照合する。リモートでの確認項目は [進捗](tasks.md) で管理する。
- 初回検査で指摘のあった API・Batch・Dashboard・管理 API・管理画面は、Java 25・Node.js 24 とアプリの依存版を維持して実行イメージを見直す。Batch の Flyway と両画面の開発機能を確認し、開発用と配布用の全対象で AC-03 を満たすまで同じ条件で再検査する。
