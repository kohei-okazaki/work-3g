# #1308 検証記録

- [x] AC-01 新 Skill の quick_validate、開発 Skill 4件からの参照、AGENTS の共通ルール、#1275 からの手順移管を確認。独立したセキュリティレビューの内容は維持。
- [x] AC-02 buildspec 3件の YAML を読み、build フェーズ以外が変更前と一致することを確認。POM、既知指摘一覧、カバレッジ設定は変更なし。
- [x] AC-03 WSL2 で Bash の構文を検査し、WSL2 と Git Bash でスタブテストを実行。個別・全体の呼び出し、詳細表示、無効な引数、失敗コード 37 の伝搬、後続停止、入力の非表示を確認。
- [x] AC-03 一時コピーで実ツールの失敗も確認。不正な POM、Python 構文エラー、npm script 欠落で各 1、子モジュールの Terraform 整形違反で 3 を返した。
- [x] AC-04 [比較測定](plan.md)とドキュメントサイトのテスト12件が完了。
- [x] AC-02・04 Git Bash で `bash ha-tools/scripts/verification/all.sh` が終了コード 0 で完了（434.023秒、31行）。Terraform は両 dev と子モジュールの fmt チェック、バックエンド無効の初期化、validate に成功。WSL2 側は各言語の実行環境が揃っていないため、実ツールによる全体実行は Windows 側で実施。
- [x] AC-02・04 Git Bash で Java 全7モジュールの JUnit 597件（失敗・エラー・スキップ 0）、Checkstyle・SpotBugs の新規指摘 0、JaCoCo 下限とレポートを確認。Dashboard と管理 API は Docker Desktop の Testcontainers で検証。
- [x] AC-02・04 Django 19件・計算 API 12件、Ruff・Django check と両方の Coverage XML（行・分岐合計 88%・98%）、管理 UI の ESLint・型検査・Vitest 148件と JUnit・Cobertura XML を確認。
- [ ] AWS 上の CodeBuild 起動・レポート公開は未検証。ローカルのゲート・出力先と YAML 比較では、実際の CI 環境の権限、Docker 接続、収集結果まで確認できない。次回 CI で該当ジョブの成否と Reports を確認する。
