# バージョン最新化 #1439 の進捗

[親 Issue](https://github.com/kohei-okazaki/work-3g/issues/1439) · [調査・採用候補](plan.md) · [更新前の結果](plan.md#更新前の検証結果) · [監査結果](plan.md#監査結果)

**2026-12-30　Phase 6 の文書更新を完了。配布保留を継続。** [開発環境の移行手順](migration.md)を追加した。 [更新前の監査](plan.md#監査結果)・[Java](java.md)・[Python](python.md)・[フロントエンド](frontend.md)・[基盤の更新結果](infra.md)を参照。アプリ8イメージ、npm 3件、pip 4件は検出0件。開発・試験用 MySQL の Critical 2件・High 42件が残る。

## 再開・記録方法

前 Phase の結果と対象 Issue を読み、基準コミットから変更された宣言・ロックを確認する。開始日に安定版、LTS、脆弱性、サポート表を再照合する。各 Issue 完了時は該当チェックと下表を更新し、見送り・失敗・未検証の理由、影響、次の作業を残す。検証コマンドはルートで `v=ha-tools/scripts/verification` を設定する。[品質基準](../../../verification.md)と既存の認証・API・DB・画面仕様を維持する。

| Phase | 状態 | 日付・基準 / 完了コミット | 結果・引継ぎ |
| --- | --- | --- | --- |
| 1 | 調査済 | 2026-12-30 / 2bbd505af | Java 1,332、Track 33、計算12、DB ツール21、管理236、Docs 61＋6、CD 15＋7 成功。Terraform 両基盤合格。監査の是正は 2・4・5 へ |
| 2 | 完了 | 2026-12-30 / 開始時 0d9ee92ab | 標準1,334、結合55、食品原本2、ブラウザ190件成功。4アプリの JAR で脆弱性検出0件。[更新結果と Phase 5 への引継ぎ](java.md) |
| 3 | 完了 | 2026-12-30 / 開始時 c4ed49d06 | Track 33＋結合4、計算12、DB 21、登録 API 1件成功。生成 SQL 40件一致。pip と Track イメージの検出0件。[更新結果と Phase 5 への引継ぎ](python.md) |
| 4 | 完了 | 2026-12-30 / 開始時 b6a9da242 | Node.js 26.15.1、npm 12.2.3。Java 963件、管理236件、E2E 189＋18件、Docs 62＋6件成功。更新前後の画面250枚は許容内。[検証と引継ぎ](frontend.md) |
| 5 | 更新・検査済、配布保留 | 2026-12-30 / 開始時 85f19e4f6 | Terraform 2基盤、モック80件、Docker 8ビルド、隔離疎通が成功。[環境差・監査・AWS 側の確認事項](infra.md) |
| 6 | 完了 | 2026-12-30 / 開始時 dd6a1a8e6 | [移行手順](migration.md)と[技術スタック](../../../../ARCHITECTURE.md#技術スタック)を更新。Docs 単体63件、静的生成、配信物6件とブラウザー確認が成功 |
| 7 | 未着手 | — | 総合検証と result.md を完成 |

## Phase 1　[現状把握と計画 #1440](https://github.com/kohei-okazaki/work-3g/issues/1440)

- [x] AGENTS、規約、ARCHITECTURE、SYS-NFR-012、既存設計、親と後続6件の範囲を照合した。
- [x] 全14モジュールとルート、隠し設定、テスト、Wrapper、CI/CD の指定箇所を抽出した。
- [x] 有効 POM・依存ツリー、npm の3ロックと実体、Python の新規 venv、Terraform の制約と取得結果を確認した。
- [x] 公式の安定版・期限、BOM と peer、非推奨・廃止、互換性、見送りと再判定条件を [plan.md](plan.md) に整理した。
- [x] 更新前のビルド・テスト・静的解析・監査結果、再現状況と未確認範囲を記録した。
- [x] 後続の順序、担当 Issue、変更対象、受入条件、再検査・復旧方針を整理した。
- [x] 計画の追加後に Docs 単体61件、静的生成、配信物6件を確認した。計画は公開一覧に追加していない。

## Phase 2　[Java #1441](https://github.com/kohei-okazaki/work-3g/issues/1441)

- [x] Phase 1 の基準と最新の差分を確認。JDK 25 LTS パッチ、Maven 3.10.3、4組の mvnw / mvnw.cmd と .mvn/wrapper を照合した。プロジェクト版は維持した。
- [x] ha-pom/pom.xml の Boot と AWS BOM、アプリ4本の Boot Plugin を更新。管理対象を個別上書きせず、実効 POM と verbose tree の競合・降格を比較した。
- [x] Starter 4.1.0 と MyBatis 3.5.20 で JAR 内の OGNL と SQL を検証。既存 SQL を維持し、専用 MySQL で Flyway 本体と手動 Plugin の履歴互換・再実行、業務処理のロールバックを確認した。
- [x] POI、jsoup、networknt と Jackson の型、他の外部依存、Plugin・解析ツールを更新。Spring MVC と Batch の削除予定 API を置き換えた。
- [x] `bash "$v/java.sh" --all` で全7子の JUnit・ArchUnit・静的解析・JaCoCo と Dashboard の資材を検証。4アプリの起動、API 契約、認証・認可、CSV / Excel、Batch の回帰テスト、AWS モックを確認した。
- [x] Tomcat と OGNL の実版、公開依存の再照合、成果物の検査を[記録](java.md#依存関係の検査)。Docker・CI の反映点を Phase 5 に引き継いだ。

## Phase 3　[Python #1442](https://github.com/kohei-okazaki/work-3g/issues/1442)

- [x] requirements 5ファイルと両 ruff.toml を照合。Track は Django 5.2.20 LTS・DRF 3.18.3・Python 3.14.11、Lambda は Python 3.15、ツールは 3.15.3 を採用。
- [x] Gunicorn、boto3 と間接依存、Coverage、Ruff を更新。settings、URL、Middleware、Serializer、署名・認可、DynamoDB Local の登録結果を確認した。
- [x] Lambda の正式ランタイムに template.yaml の Default / AllowedValues と既存スタックの更新引数を合わせた。3ハンドラーの比較で1,440応答が一致した。
- [x] 各対象の新規 venv で導入・pip check。DB ツールの unittest、DDL・DML・参照 SQL の差、専用テスト利用者の API 試験を確認した。
- [x] `bash "$v/python.sh" --all` と各採用版の個別検証、両監査グループが成功。[CI の実行環境と監査の分離](python.md#phase-5-への引継ぎ)を Phase 5 に引き継いだ。

## Phase 4　[フロントエンド #1443](https://github.com/kohei-okazaki/work-3g/issues/1443)

- [x] 管理・Docs の tar 8.2.3 と node-forge 1.6.0、全 UI の minimatch 11.0.31 を確認。3件の npm 監査で検出0件。
- [x] 3モジュールの engines・packageManager と Dashboard の .nvmrc を更新し、npm 12 でロックを生成。SHA、overrides、peer と[見送り理由](frontend.md#採用版)を確認した。
- [x] Dashboard の Maven・Vite ビルドと実行 JAR を照合。Tailwind、Alpine CSP、チャート、アイコン、型検査、ログインと登録・参照を確認。3ブラウザー×3画面幅の189件が成功。
- [x] 管理は Nuxt・Vue の安定版を維持し、Vuetify・Axios・Vitest 等を更新。`bash "$v/frontend.sh"`、local・dev ビルド、dev 生成、ログイン・権限別 CRUD・再試行の E2E が成功。
- [x] Docs は単体62件、静的生成、配信物6件が成功。組み込み SQLite、検索、画像、Mermaid の図151点と両テーマ、非掲載原本の除外を確認。PC・SP の画面キャプチャ250枚を取得した。
- [x] 3件の npm ci、ls、audit と各モジュールの型・lint・テストを確認。強制解決・基準緩和なし。Vuetify 更新後の文字色とダイアログの描画を補正。[画面比較](frontend.md#画面比較) は更新前後で全250枚が合格。設計書原本とは97枚に差（終了2）、原本の差替えなし。

## Phase 5　[Docker・基盤 #1444](https://github.com/kohei-okazaki/work-3g/issues/1444)

- [x] [Java・Maven](java.md#phase-5-への引継ぎ)・[Python](python.md#phase-5-への引継ぎ)・[Node・npm と .npmrc](frontend.md#phase-5-への引継ぎ)を Dockerfile 6本、開発用2ステージ、Compose、CI/CD、Lambda、Actions と照合。[採用版と差異の理由](infra.md#環境別の採用版)を記録した。
- [x] MySQL 9.7.4.1 を Compose と Testcontainers に反映。東京の [RDS 提供版と更新経路](infra.md#terraform-と-rds)を確認し、移行が必要な場合の手順を整理した。
- [x] 両基盤の dev と modules、ロック方針、TFLint、Trivy のハッシュを確認。CI と検証スクリプトの回帰試験に合格した。
- [x] `bash "$v/terraform.sh" --all`、モック試験、`python3 "$v/security.py" iac` を実行。[既存 Medium 7件と Low 18件](infra.md#iac-の既存指摘)を評価。AWS 反映・実 state 操作なし。
- [x] ルート基準の Compose 検証、隔離起動・疎通、linux/amd64 の --pull ビルドと全対象の Trivy 検査を実施。JSON・XML を対象別に保存した。
- [ ] [MySQL の同梱物](infra.md#mysql-の同梱物)を是正して再検査する。別配布元でも High が残り、例外承認なし。AWS 側の設定確認、実ジョブと実環境での検証は未実施。

## Phase 6　[文書と移行手順 #1445](https://github.com/kohei-okazaki/work-3g/issues/1445)

- [x] Phase 2〜5 の結果、POM・実効依存、requirements、3ロック、Dockerfile、CI/CD、IaC を現行の README・要件・設計・規約・Skill と照合。Wiki の版は [技術スタック](../../../../ARCHITECTURE.md#技術スタック) から取得する。MCP サーバーの起動版はアプリの版と独立しているため `.codex/config.toml` は変更していない。過去の検証記録は維持した。
- [x] [移行手順](migration.md)に Windows 11・WSL2、IDE、ツールの切替、検証・復旧方法、AWS 側の確認事項を記載。接続先への変更を避けるため Compose のビルドと起動、Terraform の隔離検証と実環境での作業を分離した。
- [x] 掲載は [移行手順](migration.md) だけを追加。Node.js 26.15.1、npm 12.2.3 で単体63件・静的生成・配信物6件が成功。Chromium で掲載した変更記事と Wiki の直接表示、検索からの遷移、移行手順の幅 1440 / 390 px を確認した。計画・監査結果・本表は掲載対象外。
- [x] 変更 Markdown の相対リンクと見出し、移行手順の PowerShell・Bash の構文を検査。Corretto 25.0.5.1+2 と Maven 3.10.3 で全8プロジェクトのオフライン validate、Compose 5.8.1 の config --quiet が成功。

既存 DB・ボリューム、AWS、実 state は操作していない。端末・IDE の新規セットアップと全領域の再検証は Phase 7 に引き継ぐ。Phase 5 の MySQL の指摘は未解決で例外承認なし。

## Phase 7　[総合検証 #1446](https://github.com/kohei-okazaki/work-3g/issues/1446)

- [ ] Phase 6 完了後、全 Sub-issue の差分、更新・見送り一覧、クリーン導入の再現性を確認し、`bash "$v/all.sh"` または同等の個別入口を重複なく実行。各結果を更新前と比較する。
- [ ] [検証手順](../../../verification.md)の追加 IT・E2E、専用 DB と Flyway、全ジョブ、API・画面・ファイル入出力、AWS モック・DynamoDB Local を検証。認証、エラー契約、データ、既存の品質基準を維持する。
- [ ] ha-docs で npm ci、npm test、npm run generate、`node --test tests/static/output.test.mjs`。静的配信と検索も確認する。
- [ ] npm、pip-audit、Java、Trivy image / config を再検査し、重大度・終了値・レポートと残存リスクを記録。Critical・High・不明・検査異常は配布保留。修正後に該当範囲を再検証する。
- [ ] result.md に更新前後、見送り、非互換対応、総合検証、監査、環境別の開発者作業、変更ファイル、残課題を記載。plan.md、migration.md、本表とチェック状態を最終化する。
