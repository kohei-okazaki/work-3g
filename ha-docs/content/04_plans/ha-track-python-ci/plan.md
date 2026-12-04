# ha_track Python CIの実装計画

1. `ha_track` でRuffに `B`、`UP`、`S`、`DJ` を追加し、検出された違反を修正する。Gitの除外設定で `ha_track` のパッケージマーカーを追跡できるようにする。
2. Python 3.14対応のCoverage.pyを開発依存に固定する。プロジェクトルートでDjangoのテストをラベルなしで実行し、行・分岐を計測する。
3. CodeBuildがbuildspecから `<プロジェクト名>-ha-track-coverage` を作成し、XMLを収集する。IAMコンソールで既存のサービスロールに当該グループを対象とする権限を設定する。
4. READMEにローカルとCodeBuildの手順を記載する。ローカルで通常実行とRuff違反時の終了コードを確認する。
