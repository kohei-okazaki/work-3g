# バージョン最新化 #1439 の進捗

[親 Issue](https://github.com/kohei-okazaki/work-3g/issues/1439) · [調査・採用候補](plan.md) · [更新前の結果](plan.md#更新前の検証結果) · [監査結果](plan.md#監査結果)

**2026-12-30 時点で Phase 3 の Python が完了。** 次は [Phase 4 のフロントエンド #1443](https://github.com/kohei-okazaki/work-3g/issues/1443)。[更新前の監査](plan.md#監査結果)・[Java の更新結果](java.md)・[Python の更新結果](python.md)を参照。管理画面・Docs の High と他のイメージの再検査が残るため配布保留。

## 再開・記録方法

前 Phase の結果と対象 Issue を読み、基準コミットから変更された宣言・ロックを確認する。開始日に安定版、LTS、脆弱性、サポート表を再照合する。各 Issue 完了時は該当チェックと下表を更新し、見送り・失敗・未検証の理由、影響、次の作業を残す。検証コマンドはルートで `v=ha-tools/scripts/verification` を設定する。[品質基準](../../../verification.md)と既存の認証・API・DB・画面仕様を維持する。

| Phase | 状態 | 日付・基準 / 完了コミット | 結果・引継ぎ |
| --- | --- | --- | --- |
| 1 | 調査済 | 2026-12-30 / 2bbd505af | Java 1,332、Track 33、計算12、DB ツール21、管理236、Docs 61＋6、CD 15＋7 成功。Terraform 両基盤合格。監査の是正は 2・4・5 へ |
| 2 | 完了 | 2026-12-30 / 開始時 0d9ee92ab | 標準1,334、結合55、食品原本2、ブラウザ190件成功。4アプリの JAR で脆弱性検出0件。[更新結果と Phase 5 への引継ぎ](java.md) |
| 3 | 完了 | 2026-12-30 / 開始時 c4ed49d06 | Track 33＋結合4、計算12、DB 21、登録 API 1件成功。生成 SQL 40件一致。pip と Track イメージの検出0件。[更新結果と Phase 5 への引継ぎ](python.md) |
| 4 | 未着手 | — | 両 Nuxt の tar / node-forge、全 UI の minimatch を先に解消 |
| 5 | 未着手 | — | 各 Docker ステージ、CodeBuild、RDS の版差と検査結果を記録 |
| 6 | 未着手 | — | 実測に基づく migration.md を作成 |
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

- [ ] Phase 3 完了後、管理と Docs の tar 固定と listhen 配下の node-forge、全 UI の minimatch を是正。上位制約・重複経路と監査を再確認する。
- [ ] Node LTS と npm、Dashboard の .nvmrc・engines・packageManager を合わせ、3組の package.json / package-lock.json を更新。SHA、overrides、peer を1件ずつ再評価する。
- [ ] Dashboard の Vite、Tailwind、Alpine CSP、チャート、アイコン、型検査を確認。ビルドと Playwright で PC・SP、ログインと健康情報登録・参照を確認する。
- [ ] 管理の Nuxt・Vue・Vuetify・Axios・Vitest と設定を更新。`bash "$v/frontend.sh"`、本番ビルド、dev 生成、ログイン・権限別 CRUD・再試行の E2E を行う。
- [ ] Docs は Nuxt Content、Mermaid、Sass と設定を検証。単体、静的生成、配信物検査、検索、図、画面キャプチャと非掲載原本の除外を確認する。
- [ ] 3件の npm ci、ls、audit、型・lint・テストを確認。強制解決や基準緩和をしない。UI に表示差があれば [画面キャプチャ手順](../../../README.md#画面キャプチャの自動取得) に従う。

## Phase 5　[Docker・基盤 #1444](https://github.com/kohei-okazaki/work-3g/issues/1444)

- [ ] [Phase 2 の Java・Maven](java.md#phase-5-への引継ぎ)と [Phase 3 の Python](python.md#phase-5-への引継ぎ)、Phase 4 の実版を集め、Dockerfile 6本と開発用2ステージ、Compose、CI/CD、Lambda、Actions を照合。local / Docker / CI / dev の差と理由を表にする。
- [ ] MySQL のセキュリティパッチを Compose と Testcontainers で検証。RDS 提供版・更新経路を確認し、メジャー変更・データ移行・再作成は別 Issue 用に整理する。
- [ ] 両スタックの dev/versions.tf、modules/variables.tf、ロック追跡方針、TFLint、Trivy・ハッシュ、各検証スクリプトを点検する。
- [ ] `bash "$v/terraform.sh" --all`、モック試験、`python3 "$v/security.py" iac` を実行。既存 Medium と Low の要否を記録。AWS 反映、state 操作、apply / destroy は行わない。
- [ ] ルート基準の Compose 検証、隔離環境での起動・疎通、linux/amd64 で --pull ビルドと全対象の Trivy 検査を行う。image.json / XML を対象ごとに退避する。

## Phase 6　[文書と移行手順 #1445](https://github.com/kohei-okazaki/work-3g/issues/1445)

- [ ] Phase 5 完了後、ルート・各 README、ARCHITECTURE、SYS-NFR-012、設計・運用・検証手順、ha-tools/docker、AGENTS、.agents/guidelines と skills の現役記述を実装と照合する。過去の記録は維持する。
- [ ] 同じ階層に migration.md を作成。Windows 11 / WSL2、Eclipse / VS Code、JDK / Maven、venv、npm ci、Docker、Terraform、CodeBuild 外部設定を具体的なコマンド・確認値・復旧方法付きで案内する。
- [ ] 既存データを保持できること、リンク、検索と掲載範囲、Docs の静的配信を確認する。

## Phase 7　[総合検証 #1446](https://github.com/kohei-okazaki/work-3g/issues/1446)

- [ ] Phase 6 完了後、全 Sub-issue の差分、更新・見送り一覧、クリーン導入の再現性を確認し、`bash "$v/all.sh"` または同等の個別入口を重複なく実行。各結果を更新前と比較する。
- [ ] [検証手順](../../../verification.md)の追加 IT・E2E、専用 DB と Flyway、全ジョブ、API・画面・ファイル入出力、AWS モック・DynamoDB Local を検証。認証、エラー契約、データ、既存の品質基準を維持する。
- [ ] ha-docs で npm ci、npm test、npm run generate、`node --test tests/static/output.test.mjs`。静的配信と検索も確認する。
- [ ] npm、pip-audit、Java、Trivy image / config を再検査し、重大度・終了値・レポートと残存リスクを記録。Critical・High・不明・検査異常は配布保留。修正後に該当範囲を再検証する。
- [ ] result.md に更新前後、見送り、非互換対応、総合検証、監査、環境別の開発者作業、変更ファイル、残課題を記載。plan.md、migration.md、本表とチェック状態を最終化する。
