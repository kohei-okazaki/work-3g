# ha_track Python CIの作業項目

- [x] AC-01 Ruff 0.17.1で両チェックが成功。隔離コピーで静的解析違反とフォーマット違反を個別に入れ、各チェックがファイルを修正せず終了コード1を返すことを確認した。
- [x] AC-02 Python 3.14.8とDjango 5.2.18で既存の15件が全件成功。隔離コピーでは `api` の外に追加した確認用テストも自動検出した。
- [x] AC-03 Coverage.py 7.13.5でコンソールとCobertura XMLを出力。行88.64%（117/132）、分岐85.00%（17/20）。`.coverage` と `coverage.xml` のGit除外を確認した。
- [x] AC-04 buildspecのCobertura XML収集設定を確認した。サービスロールのレポート権限はユーザーがIAMコンソールで設定済み。
- [x] AC-05 READMEにローカルの実行コマンドを記載し、buildspecのコマンドと照合した。
- [ ] CodeBuildのPRビルドでレポートの取り込みを確認する。
