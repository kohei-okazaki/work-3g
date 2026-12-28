# #1331 実施記録

- [x] AC-01・03 共通判定を [回帰テスト](../../../../ha-tools/scripts/verification/test_security.py) と既存の test.sh で確認した。Node.js 24.15.0・npm 11.12.1 の 3 ロックと、pip-audit 2.10.1 の 4 モジュールは検出 0 件。Windows ではサービスに Python 3.14.10、補助ツールに 3.15.0 を使用した。Linux では 3.14.11 で CodeBuild と同じ一括監査に成功した。公開 API から GHSA と CVE の両方で重要度を取得できた。
- [x] AC-02・03 Trivy 0.77.0 で下表の判定を確認した。配布 5 ジョブの build・post_build をスタブで実行し、成功時のみ push、ビルド失敗・検出・検査異常では停止することを確認した（20 ケース）。
- [x] AC-04 CodeBuild、定期実行、Dependabot の YAML、登録先とリポジトリの依存ファイルの対応、actionlint を確認した。
- [x] AC-05 [検出後の手順](../../../verification.md#脆弱性検査)・関連スキルを更新した。GitHub API で 2026-12-20 時点の Alerts 有効、Security Updates 無効を確認した。設定変更は行っていない。
- [x] AC-02・03 初回検査の 6 サービスで、開発用・配布用イメージの Critical・High・不明がすべて 0 件になった。詳細は下表の再検査結果を参照。
- [ ] 外部確認　CodeBuild の起動条件・保存・配布停止、既定ブランチでの定期実行、通知到達を確認する。
- [ ] 残存指摘を対象版と照合し、修正・再検査する。例外承認はない。
- [x] AC-06 ECR・配布手順・公開サブネットを変更した。5 ジョブのスタブ検証 30 ケース、常駐 4 サービスの成果物からの模擬配布、[配布テスト](../../../../ha-infra/cd/test_deploy_ecs.py) 7 件が成功した。
- [x] AC-07 暗号化と鍵の権限を設定し、Terraform 1.17.3・AWS Provider 6.75.0 のモックテスト（アプリ 10 件・分析 2 件）、fmt・validate・TFLint 0.66.0、IaC 再検査に成功した。
- [x] AC-08 dev の作成と削除を見直した。Terraform のモックテスト（アプリ 16 件・分析 2 件）、両基盤の fmt・validate・TFLint、配布テスト 7 件、IaC 再検査に成功した。
- [ ] AWS での確認が許可されたら、[dev の構築手順](../../../../ha-infra/terraform/README.md)に沿って DB 初期設定、鍵と配布権限、ECS 更新と切り戻し、分析・通知、削除後の残存リソースと再作成を検証する。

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

## 2026-12-21 脆弱性の再検査結果

Trivy 0.77.0 と [共通検査スクリプト](../../../../ha-tools/scripts/verification/security.py) で、`becbdcc3c` を基に High 対応と dev の削除条件を反映した作業ツリーの IaC 3 対象を再検査した。イメージ 8 件は同コミットのビルド結果（脆弱性 DB は同日 22:07 日本時間更新版）。各行は同一 ID の重複を含む検出件数と対象別の終了コードを示す。

**Terraform の High は 16 件から 0 件になり、`security.py iac` の終了コードは 1 から 0 に変わった。** [#1288](https://github.com/kohei-okazaki/work-3g/issues/1288) の[送信規則の変更](../../../../ha-infra/terraform/01_applications/modules/security_groups.tf)で解消した Critical 7 件と Low 7 件の再発もない。

| 対象 | Critical | High | Medium | Low | 不明 | 終了コード |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 01_applications | 0 | 0 | 6 | 14 | 0 | 0（警告） |
| 02_analytics | 0 | 0 | 0 | 1 | 0 | 0（警告） |
| 計算 API テンプレート | 0 | 0 | 1 | 3 | 0 | 0（警告） |
| ha-api | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-batch（開発用） | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-batch（配布用） | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-dashboard（開発用） | 0 | 0 | 0 | 0 | 0 | 0 |
| ha-dashboard（配布用） | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-root-api | 0 | 0 | 1 | 0 | 0 | 0（警告） |
| ha-root-front | 0 | 0 | 0 | 0 | 0 | 0 |
| ha-track | 0 | 0 | 0 | 0 | 0 | 0 |

### Terraform の High 16 件への対応

- AWS-0030・0031（各 5 件）　ECR の push 時検査を有効化し、タグの上書きを禁止した。CodeBuild のビルド ID からタグを生成し、常駐 4 サービスは ECS タスク定義を自動更新する。Batch のタグは Terraform で指定する。
- AWS-0164（2 件）　公開サブネットの IPv4 自動付与を停止した。ECS と踏み台が必要とする個別指定は維持した。
- AWS-0131・0080・0132・0095（各 1 件）　踏み台のルート EBS、RDS、共用 S3、分析通知用 SNS に暗号化を設定した。共用 S3 と Athena 結果の鍵を統一し、SNS は別の鍵を使用する。

### 開発日の作成と終了時の削除

- 変更前のモックでは RDS と共用 S3 の KMS キーの置換が `prevent_destroy` で停止した。[削除条件のテスト](../../../../ha-infra/terraform/01_applications/modules/tests/dev_lifecycle.tftest.hcl)で修正後の置換、共用 S3 の自動削除が既定で無効、明示した dev で有効、prd では拒否されることを確認した。
- [アプリ基盤のモック](../../../../ha-infra/terraform/01_applications/modules/tests/security.tftest.hcl)で希望数 0 の作成、削除許可の反映、DB 設定後の踏み台撤去と 2 サービスの起動、配布タグと分析用の鍵の引き継ぎ、テスト終了時の削除を確認した。[分析基盤](../../../../ha-infra/terraform/02_analytics/modules/tests/security.tftest.hcl)ではクエリ上限 100 MiB・ログ保持 1 日も確認した。実際の AWS リソースと料金は未確認。
- 別途、踏み台・初回作成・共用 S3 の削除許可を有効にした設定でもアプリ基盤を検査した。Critical・High・不明は 0 件、Medium 6 件、Low 14 件、共通判定の終了コードは 0。上表には重複計上していない。
- IaC の Medium 7 件のうち DynamoDB の時点復旧、RDS のバックアップ保持・削除保護、共用 S3 のバージョニングの 4 件は、破棄可能な dev の前提で無効を維持する。復旧が必要な用途に流用しない。VPC Flow Logs、RDS の IAM 認証、計算 API のアクセスログの 3 件は別途検討する。
- Low 18 件を含む JSON・JUnit XML とモックのログは `target/security/dev-cost/` に保存した。追加検査は `01_applications-setup`。除外・例外承認はなく、例外期限の設定もない。

### イメージの検査条件と残存警告

イメージはローカルで `docker build --pull --platform linux/amd64` を使って検証用タグにビルドし、`security.py image` で個別に判定した。Batch と Dashboard は Compose の開発用（`--target development`）と配布用の最終ステージをそれぞれ検査した。API・管理 API は両環境で同じ最終ステージを使う。検査の除外・例外は追加していない。

実行 JAR を含む 5 イメージに残った Medium はすべて `ognl:ognl` 3.4.4（CVE-2026-113730、Trivy の修正版は 3.4.13）。

### ベースイメージ更新時の対応

CodeBuild のイメージ配布 5 ジョブ、GitHub Actions の週次・手動検査、ローカルの `docker.sh build` に `--pull` を追加した。ビルドごとに指定タグの更新をレジストリで確認する。Compose のビルド計画で 6 サービスの `pull=true` を確認した。Java と画面の 5 モジュールではアプリの依存バージョンを維持した。

- API・管理 API・Dashboard 配布用の High 12 件は、Ubuntu の OS パッケージ 6 件と `/usr/bin/pebble` の Go 標準ライブラリ 6 件だった。Java の配布用を Temurin JRE 25 の Alpine 3.24 版に揃え、BusyBox 1.37.0-r35、OpenSSL 3.5.10-r0 などに更新した。各 JAR で Spring Boot のレイヤー一覧、UTF-8、日本時間のゾーン情報、CA 証明書を確認した。
- [Batch](../../../../Dockerfile.ha-batch) は Maven のビルドキャッシュとソースを実行イメージから外した。開発用の Batch・Dashboard では Maven 3.10.3（Guava 33.8.0-jre）を使う。Batch の開発用で `ha-db` のビルド、マイグレーション SQL の配置、Flyway プラグインの `info` ゴールの解決を確認した。DB の変更は実行していない。
- [Dashboard](../../../../Dockerfile.ha-dashboard) と [管理画面](../../../../Dockerfile.ha-root-front) は npm をビルド時に使い、開発用イメージには Node.js 24 とロックファイルから導入した依存をコピーした。npm 同梱の `tar` を含まず、Trivy はそれぞれ 142 件・651 件の Node.js パッケージを検査した。Vite の資材生成、Nuxt のトップページと起動後に追加した静的ファイルの HTTP 200 を確認した。
- [ha-track](../../../../Dockerfile.ha-track) は `--pull` だけでは初回から件数が変わらなかったため、Python 3.14.11 を維持して Alpine 3.25 に切り替えた。
- ha-track の初回の Critical は libxml2、libxml2-dev、linux-libc-dev、openssh-client で、いずれも修正版の記載がなかった。Debian slim 版では High 52 件と不明 11 件が残った。Alpine 3.25 版ではこれらの Critical の対象を含まず、残った High 5 件に個別に対応できた。
- BusyBox 系 3 パッケージを 1.38.0-r13、sqlite-libs を 3.54.1-r1 に更新した。pip 同梱の setuptools 70.3.0 は、インストールと依存整合性の確認後に pip と再導入用の ensurepip を取り除くことで解消した。実行用 Python 依存 12 件の版は変えていない。
- 変更後は OS 30 件と Python 12 件の検査を確認した。Trivy のサポート期限一覧に Alpine 3.25 が未登録との警告が出るため、期限は [Alpine 公式のリリース一覧](https://alpinelinux.org/releases/)で確認した。3.25 系のサポート期限は 2028-11-01。
- 日本時間の処理に必要な tzdata を導入し、Compose は Python を直接起動する。ネットワークを遮断したイメージ内で Django の 31 テスト、SQLite、Asia/Tokyo、CA 証明書を確認した。Gunicorn と Compose の両起動コマンドで `/healthz` の GET 200・POST 405、連携 API の許可外ホスト 400・署名なし 401 を確認した。

ECR への登録や稼働環境の更新は行っていない。IaC の指摘と Java の Medium は継続対応とする。
