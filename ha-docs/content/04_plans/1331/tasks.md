# #1331 実施記録

- [x] AC-01・03 共通判定を [回帰テスト](../../../../ha-tools/scripts/verification/test_security.py) と既存の test.sh で確認した。Node.js 24.15.0・npm 11.12.1 の 3 ロックと、pip-audit 2.10.1 の 4 モジュールは検出 0 件。Windows ではサービスに Python 3.14.10、補助ツールに 3.15.0 を使用した。Linux では 3.14.11 で CodeBuild と同じ一括監査に成功した。公開 API から GHSA と CVE の両方で重要度を取得できた。
- [x] AC-02・03 Trivy 0.77.0 で下表の判定を確認した。配布 5 ジョブの build・post_build をスタブで実行し、成功時のみ push、ビルド失敗・検出・検査異常では停止することを確認した（20 ケース）。
- [x] AC-04 CodeBuild、定期実行、Dependabot の YAML、登録先とリポジトリの依存ファイルの対応、actionlint を確認した。
- [x] AC-05 [検出後の手順](../../../verification.md#脆弱性検査)・関連スキルを更新した。GitHub API で 2026-12-20 時点の Alerts 有効、Security Updates 無効を確認した。設定変更は行っていない。
- [x] AC-02・03 初回検査の 6 サービスで、開発用・配布用イメージの Critical・High・不明がすべて 0 件になった。詳細は下表の再検査結果を参照。
- [ ] 外部確認　CodeBuild の起動条件・保存・配布停止、既定ブランチでの定期実行、通知到達を確認する。
- [ ] 残存指摘を対象版と照合し、修正・再検査する。例外承認はない。

## 初回検査結果

2026-12-20 に作業ツリーの IaC と手元の `work3g/<対象>:local` を検査した。各行は検出件数で、同一 ID の重複を含む。イメージは配布用の再ビルドや稼働中の環境とは一致を確認していない。検査の仕組みの動作確認と、対象自体の合否を区別する。

| 対象 | Critical | High | Medium | Low | 不明 | 終了コード |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 01_applications | 7 | 15 | 6 | 21 | 0 | 1 |
| 02_analytics | 0 | 1 | 0 | 1 | 0 | 1 |
| 計算 API テンプレート | 0 | 0 | 1 | 3 | 0 | 0（警告） |
| ha-api | 0 | 12 | 149 | 5 | 0 | 1 |
| ha-batch | 0 | 22 | 785 | 114 | 0 | 1 |
| ha-dashboard | 1 | 42 | 800 | 115 | 0 | 1 |
| ha-root-api | 0 | 12 | 149 | 5 | 0 | 1 |
| ha-root-front | 20 | 574 | 1479 | 1405 | 159 | 1 |
| ha-track | 4 | 355 | 1110 | 1383 | 169 | 1 |

## 2026-12-21 ベースイメージ更新後の再検査

CodeBuild のイメージ配布 5 ジョブ、GitHub Actions の週次・手動検査、ローカルの `docker.sh build` に `--pull` を追加した。ビルドごとに指定タグの更新をレジストリで確認する。Compose のビルド計画で 6 サービスの `pull=true` を確認した。

ローカルで `docker build --pull --platform linux/amd64` を使って検証用タグにビルドし、Trivy 0.77.0 で検査した。Batch と Dashboard は Compose の開発用（`--target development`）と配布用の最終ステージをそれぞれ検査した。API・管理 API は両環境で同じ最終ステージを使う。

表のイメージは `--pull` と追加対応後の結果。配布時と同じ `security.py image` で判定し、検査の除外・例外は追加していない。IaC の先頭 3 行は比較用に初回の結果を再掲した。

| 対象 | Critical | High | Medium | Low | 不明 | 終了コード |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 01_applications | 7 | 15 | 6 | 21 | 0 | 1 |
| 02_analytics | 0 | 1 | 0 | 1 | 0 | 1 |
| 計算 API テンプレート | 0 | 0 | 1 | 3 | 0 | 0（警告） |
| ha-api | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-batch（開発用） | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-batch（配布用） | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-dashboard（開発用） | 0 | 0 | 0 | 0 | 0 | 0 |
| ha-dashboard（配布用） | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-root-api | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-root-front | 0 | 0 | 0 | 0 | 0 | 0 |
| ha-track | 0 | 0 | 0 | 0 | 0 | 0 |

Java と画面の 5 モジュールではアプリの依存バージョンを維持した。実行 JAR を含む 5 イメージに残った Medium はすべて `ognl:ognl` 3.4.4（CVE-2026-113730、Trivy の修正版は 3.4.13）。

- API・管理 API・Dashboard 配布用の High 12 件は、Ubuntu の OS パッケージ 6 件と `/usr/bin/pebble` の Go 標準ライブラリ 6 件だった。Java の配布用を Temurin JRE 25 の Alpine 3.24 版に揃え、BusyBox 1.37.0-r35、OpenSSL 3.5.10-r0 などに更新した。各 JAR で Spring Boot のレイヤー一覧、UTF-8、日本時間のゾーン情報、CA 証明書を確認した。
- [Batch](../../../../Dockerfile.ha-batch) は Maven のビルドキャッシュとソースを実行イメージから外した。開発用の Batch・Dashboard では Maven 3.10.3（Guava 33.8.0-jre）を使う。Batch の開発用で `ha-db` のビルド、マイグレーション SQL の配置、Flyway プラグインの `info` ゴールの解決を確認した。DB の変更は実行していない。
- [Dashboard](../../../../Dockerfile.ha-dashboard) と [管理画面](../../../../Dockerfile.ha-root-front) は npm をビルド時に使い、開発用イメージには Node.js 24 とロックファイルから導入した依存をコピーした。npm 同梱の `tar` を含まず、Trivy はそれぞれ 142 件・651 件の Node.js パッケージを検査した。Vite の資材生成、Nuxt のトップページと起動後に追加した静的ファイルの HTTP 200 を確認した。
- [ha-track](../../../../Dockerfile.ha-track) は `--pull` だけでは初回から件数が変わらなかったため、Python 3.14.11 を維持して Alpine 3.25 に切り替えた。
- ha-track の初回の Critical は libxml2、libxml2-dev、linux-libc-dev、openssh-client で、いずれも修正版の記載がなかった。Debian slim 版では High 52 件と不明 11 件が残った。Alpine 3.25 版ではこれらの Critical の対象を含まず、残った High 5 件に個別に対応できた。
- BusyBox 系 3 パッケージを 1.38.0-r13、sqlite-libs を 3.54.1-r1 に更新した。pip 同梱の setuptools 70.3.0 は、インストールと依存整合性の確認後に pip と再導入用の ensurepip を取り除くことで解消した。実行用 Python 依存 12 件の版は変えていない。
- 変更後は OS 30 件と Python 12 件の検査を確認した。Trivy のサポート期限一覧に Alpine 3.25 が未登録との警告が出るため、期限は [Alpine 公式のリリース一覧](https://alpinelinux.org/releases/)で確認した。3.25 系のサポート期限は 2028-11-01。
- 日本時間の処理に必要な tzdata を導入し、Compose は Python を直接起動する。ネットワークを遮断したイメージ内で Django の 31 テスト、SQLite、Asia/Tokyo、CA 証明書を確認した。Gunicorn と Compose の両起動コマンドで `/healthz` の GET 200・POST 405、連携 API の許可外ホスト 400・署名なし 401 を確認した。

ECR への登録や稼働環境の更新は行っていない。IaC の指摘と Java の Medium は継続対応とする。
