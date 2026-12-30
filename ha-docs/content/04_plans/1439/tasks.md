# バージョン最新化 #1439 の進捗

[親 Issue](https://github.com/kohei-okazaki/work-3g/issues/1439) · [調査・採用候補](plan.md) · [更新前の結果](plan.md#更新前の検証結果) · [監査結果](plan.md#監査結果)

**2026-12-30　Phase 7 は条件付き完了。** [総合判定・親 Issue の各完了条件](result.md)と[開発環境の移行手順](migration.md)を参照。開発 DB を含む9イメージ、npm 3対象、pip 4対象、Java 公開232座標と実行 JAR 4本で最終検出0件。IaC の既存 Medium 7件・Low 18件、画面原本差、AWS と端末での未検証事項が残る。既存の配布保留は継続。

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
| 7 | 条件付き完了 | 2026-12-30 / 開始時 04294535e | Java 1,334＋結合59＋原本2、管理236、E2E 189＋18、Docs 63＋6。MySQL 同梱物を是正。[残課題と再実行方法](result.md#7-残課題と再実行方法) |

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
- [x] [MySQL の同梱物](infra.md#mysql-の同梱物)の是正を Phase 7 で完了。開発用の派生イメージをビルドし、[再検査と隔離復元](result.md#開発試験用-mysql)に合格した。公式タグ単体の検査結果は保持した。

## Phase 6　[文書と移行手順 #1445](https://github.com/kohei-okazaki/work-3g/issues/1445)

- [x] Phase 2〜5 の結果、POM・実効依存、requirements、3ロック、Dockerfile、CI/CD、IaC を現行の README・要件・設計・規約・Skill と照合。Wiki の版は [技術スタック](../../../../ARCHITECTURE.md#技術スタック) から取得する。MCP サーバーの起動版はアプリの版と独立しているため `.codex/config.toml` は変更していない。過去の検証記録は維持した。
- [x] [移行手順](migration.md)に Windows 11・WSL2、IDE、ツールの切替、検証・復旧方法、AWS 側の確認事項を記載。接続先への変更を避けるため Compose のビルドと起動、Terraform の隔離検証と実環境での作業を分離した。
- [x] 掲載は [移行手順](migration.md) だけを追加。Node.js 26.15.1、npm 12.2.3 で単体63件・静的生成・配信物6件が成功。Chromium で掲載した変更記事と Wiki の直接表示、検索からの遷移、移行手順の幅 1440 / 390 px を確認した。計画・監査結果・本表は掲載対象外。
- [x] 変更 Markdown の相対リンクと見出し、移行手順の PowerShell・Bash の構文を検査。Corretto 25.0.5.1+2 と Maven 3.10.3 で全8プロジェクトのオフライン validate、Compose 5.8.1 の config --quiet が成功。

Phase 6 の終了時点で未解決だったイメージの指摘は Phase 7 で是正。端末・IDE の新規セットアップと AWS 実環境は引き続き未確認。

## Phase 7　[総合検証 #1446](https://github.com/kohei-okazaki/work-3g/issues/1446)

- [x] Phase 1〜6 の宣言・ロック・実効依存・CI/CD を照合。見送りと理由、上位の制約による版差、未確認の実環境を [採用版と見送り一覧](result.md#1-バージョン更新一覧) に整理した。
- [x] ルートの `all.sh` が Dashboard の JaCoCo で停止。初回の実行データとクラス ID が49件不一致。分離先で `java.sh --all` は全84件一致、全8プロジェクトで clean verify 合格。Checkstyle 0、SpotBugs 新規0・既知99。管理画面のタイムアウト1件は単独41件と全236件の再実行で成功。下限・検査条件の変更なし。
- [x] 専用 MySQL で5ジョブの0件時動作と SQS 取得異常を確認する [結合試験4件](../../../../ha-batch/src/test/java/jp/co/ha/batch/BatchJobMySqlTest.java)を追加。日次 JobSet、栄養情報、死活監視を含む全ジョブを起動。結合59件、食品原本2件、シェル7件、分析側11件が成功。
- [x] Python は新規 venv で各採用版を検証。Track 33＋DynamoDB Local 4、計算12、DB 21、登録 API 旧新各1件。計算1,440応答・SQL 40ファイルが一致。Terraform は両基盤で合格、モック80件と CD 15＋7件が成功。CloudFormation のローカルパス警告3件は模擬 package 後0件。
- [x] Dockerfile.mysql で mysql-shell を除去し、OS と gosu を更新。Compose、Testcontainers、Java CI、脆弱性検査、CloudShell 用の手順を統一。タグ不一致とビルド失敗時の判定をテストした。認証のレビュー資料に残る旧 JWT の前提を実際のセッション・CSRF と拒否試験に修正した。
- [x] 最終9イメージのビルド・検査、隔離環境での起動・疎通、架空データのダンプ復元に成功。Batch 開発用の初回検査異常は同一 ID と再ビルド後の再検査で解消。npm、pip、Java、Trivy の [結果と検出 ID](result.md#5-脆弱性検査結果) を記録した。
- [x] Dashboard 189件、管理画面18件が成功。Docs は npm ci、単体63件、静的生成、配信物6件、PC・SP での表示、検索、図と画像の拡大を検証。総合結果を非掲載に保つ試験を追加した。
- [x] 250枚を再撮影し、更新前との比較は Chromium 159 と同版161の両方で全件許容内。管理 API のブラウザー結合も成功。[画面の比較](result.md#画面の比較) と証跡を記録した。
- [ ] 保存原本との比較は97枚差（終了2）。96枚は更新前からの差、追加1枚は更新前後で1ピクセル差。基準は変更せず、原本を更新するかは別途確認する。
- [x] [総合結果](result.md)、[調査記録](plan.md)、[移行手順](migration.md)、本表を更新し、#1446 と #1439 の各完了条件を判定した。
- [ ] 既存の配布保留・IaC 指摘について、管理者が是正要否と承認条件を確認する。実 AWS・実 CI、実データの復旧、OS・IDE の新規導入とバッチ全条件の網羅は [未確認の範囲](result.md#7-残課題と再実行方法) に記載した。
