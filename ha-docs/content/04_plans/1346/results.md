# Java のアーキテクチャ統一結果

[Issue #1346](https://github.com/kohei-okazaki/work-3g/issues/1346) の [仕様](spec.md)・[計画](plan.md) に沿って、[クラスとパッケージの対応表](classes.md) に移動、統合、廃止、新設を記録した。比較元は `d69de7ca0`。DB 定義、API 契約、画面遷移、既存ライブラリの版は変更していない。

## レビュー対応後の構成と検証

`2a2de195c` からの変更を集計した。業務 Controller は ha-api に 2 件、ha-dashboard に 12 件、ha-root に 23 件ある。同じ機能に対応する名前の Service を持つ Controller は 1 件から 37 件に増えた。3 アプリの `ServiceImpl` は認証やファイル処理などの補助サービスを含めて 38 件から 47 件に変わった。業務処理は ha-business の既存の機能用 Service に委ね、DB 定義や公開 API は維持した。

- 健康情報の登録者は `seqUserId`、健康情報は `seqHealthInfoId` で区別する。外部 API と MyBatis のバインド名は契約を維持した。
- [命名規則](../../../verification.md) で指定した 5 型のフィールドはテストを含めて 52 件。検査用の例では、指定の 5 つの名前が通り、誤った 5 つの名前と通常の Service・Component の命名違反 2 件、メソッド順の違反 3 件を Checkstyle が検出した。
- `bash ha-tools/scripts/verification/java.sh --all` で全 7 モジュールの JUnit 1,010 件が成功した。ArchUnit 19 件を含み、スキップは 0 件。JaCoCo の行は 93.62%（7,675/8,198）、分岐は 88.54%（1,236/1,396）。Checkstyle は 0 件、SpotBugs は既知の 105 件のみで、新規指摘はなかった。
- 専用 MySQL の 26 件、OpenAPI の 2 件、Dashboard の Playwright 117 件（3 ブラウザー × 3 画面幅 × 13 ケース）がすべて成功した。標準検証と結合・ブラウザー検証は出力先を分け、同じソース・ビルド設定で順に実行した。AWS や Slack の実サービスには接続していない。

## 初回移行時の構成

以下は初回移行時点の比較と検証記録。

| 項目 | 変更前 | 変更後 |
| --- | ---: | ---: |
| 責務違反のクラス数（禁止された直接依存） | 24 | 0 |
| パッケージ配置違反数 | 108 | 0 |
| 重複した業務処理の組数（下記の2経路） | 2 | 0 |
| 不正なモジュール間依存数 | 0 | 0 |
| 循環依存のグループ数 | 1 | 0 |
| Controller | 37 | 37 |
| モジュール固有 Service | 13 | 38 |
| 機能用 Service | 11 | 30 |
| CRUD 用 Service | 41 | 27 |
| 本体 Java ファイル | 557 | 615 |
| 本体 Java 行数 | 49,080 | 51,398 |
| ArchUnit テストメソッド | 0 | 16 |

集計対象は Maven の 7 子モジュール。行数は `src/main/java` 配下の物理行で、空行とコメントを含む。Web 3 アプリと業務層の Controller は Spring の Controller または RestController、Service は末尾が `ServiceImpl` の具象クラスで数えた。契約と実装の両方を配置判定に含めた。契約、アプリ別の変換処理、業務別の実装を分けたため、CRUD の統合後もファイル数と行数は増加した。

- 責務違反は Controller が業務 Service・CRUD・Mapper を import するか、アプリの Service が CRUD・Mapper を import するクラスの数。旧 Component 内の業務判断など、依存だけでは判断できない項目は下表で別に扱った。違反クラスを重複して数えていない。
- 不正な依存は許可方向に反したモジュール間の import で、循環は各機能の先頭パッケージ間に相互到達経路があるグループを数えた。管理 API は `contents` 直下を機能とする。旧業務層の `api`、`component`、`db`、`dto`、`healthInfo`、`io` の循環を、問い合わせ状態の参照方向の修正、DTO・画面機能と計算の分離で解消した。変更後はバイトコードを ArchUnit でも検査する。
- 重複は、登録と編集の健康指標計算、Dashboard の単票と一括登録の送信・ログ記録を各 1 組とした。業務条件が異なる一般利用者と管理者の認可、Batch の採番とチャンク管理は別処理として維持した。

変更前に直接依存を検出したクラスは次のとおり。

`AuthServiceImpl`、`UserEditApiController`、`UserEntryApiController`、`UserRetrieveController`、`TopApiController`、`InquiryStatusMtListApiController`、`RoleMtListApiController`、`NoteDeleteApiController`、`NoteEditApiController`、`NoteEntryApiController`、`NoteListApiController`、`JobServiceImpl`、`HealthInfoEditApiController`、`HealthInfoServiceImpl`、`AppUserServiceImpl`、`ApiLogServiceImpl`、`HealthInfoReferenceApiController`、`HealthInfoRegistApiController`、`LoginController`、`HealthInfoFileRegistController`、`HealthInfoReferenceController`、`HealthInfoRegistController`、`HealthInfoRefDetailServiceImpl`、`HealthInfoReferServiceImpl`。

## 責務の移管と例外

| 分類 | 対象 | 対応 |
| --- | --- | --- |
| 準拠・維持 | ha-common、ha-db | 汎用処理、暗号処理、マスキング、検索条件、Mapper と XML を維持。業務判断の追加なし。 |
| 配置違反 | Web と業務の Service | 機能別の `service` と `service.impl` に分離。管理 API は `contents` 配下、健康情報は `healthinfo` で統一。画面認証とダウンロードのアダプターは Dashboard に移動。 |
| 責務違反 | ha-api | HTTP の基底、リクエスト・応答の変換を API に移管。利用判定は `HealthApiAccessService`、記録の確認は `HealthRecordService`、登録は `HealthRegistrationService` が担当する。 |
| 責務違反 | Dashboard | 利用者・設定は `UserAccountService`、直近値と目標は `LoginOverviewService`、照会とダウンロード対象は `HealthHistoryService` に移管。回復処理は既存の業務境界を維持。セッション、CSV・Excel、グラフは画面の入出力として扱う。 |
| 責務違反 | 管理 API | 管理者と権限更新を `AdministratorRegistrationService` と `AdministratorUpdateService` に、一般利用者編集を `AppUserMaintenanceService` に移管。健康情報編集、メモ、登録件数集計は `HealthRevisionService`、`NoteManagementService`、`RegistrationSummaryService` に移管。 |
| 責務違反 | お知らせ・問い合わせ・計算 | `NewsMaintenanceService` が本文編集、論理削除と通知順を管理。`InquiryWorkflowService` が受付、応答、集計条件を管理。カロリーと肺活量の計算要求は各機能の Service に集約。 |
| 重複 | 健康情報 | `HealthMeasurementCalculator` は外部計算と BMI 範囲判定を共有し、登録の整数比較と編集の小数比較を分ける。`HealthSubmissionService` は単票と一括の採番・送信・記録を共有し、`HealthSubmissionValidator` で所有者を確認する。 |
| 統合・廃止 | DB 操作 | 3 件の専用検索（通信履歴、ジョブ履歴、問い合わせ状態）を機能用 Service に移管。同一表の書き込み等をまとめ、操作名で区切った CRUD の階層を廃止した。 |
| 例外 | 共通契約 | Spring Security の `UserDetailsService` と共通の CSV・Excel インターフェースは既存契約を実装する。同じ契約を重ねて定義しない。アプリ間通信の型や共通ファイル形式は利用側と共有する。 |
| 例外 | 実行基盤 | Spring 設定、MapperScan、セキュリティのフィルター、Batch の Reader・Writer と `queryId` は Web の業務呼び出しとは別。認証情報とトランザクション ID の取得時点が異なる Batch は既存の送信順を維持する。死活監視の Actuator に業務 Service を追加しない。 |

### 依存関係と更新境界

本番の Maven モジュール依存は [依存方向](../../../../ARCHITECTURE.md#maven-モジュールの依存方向) を維持した。親 POM にテストスコープの ArchUnit 1.5.1 を追加した。既存の JUnit、Surefire、Java CI がモジュールごとの `*ArchitectureTest` を実行する。実行時に本体と必要な依存先の代表クラスの読み込みを検査し、Web からの直接参照、CRUD の逆依存、配置、モジュール・機能間の循環を検出する。

利用者・管理者更新は `UserWriteTransaction`、回復とキューは既存のロック、読取専用、分離レベルを維持した。CRUD は外側の更新に参加し、個別操作のロールバック条件を維持する。DB と外部通知は従来の順序で処理し、外部サービスのロールバックを前提にしない。[DI 設計](../../03_design/00_共通仕様/Springの依存性注入.md) を参照する。

## 品質指標

標準の `bash ha-tools/scripts/verification/java.sh --all` による結果。結合テストとブラウザー回帰は別集計。カバレッジは各 XML の対象行と分岐を合算した。下限は従来どおり各モジュールで判定した。

| 指標 | 変更前 | 変更後 |
| --- | ---: | ---: |
| JUnit 実行件数 | 922 | 958 |
| 成功 | 922 | 958 |
| 失敗・エラー | 0 | 0 |
| スキップ | 0 | 0 |
| JaCoCo 行 | 90.25%（7,293/8,081） | 89.90%（7,324/8,147） |
| JaCoCo 分岐 | 87.55%（1,202/1,373） | 87.45%（1,212/1,386） |
| Checkstyle | 0 | 0 |
| SpotBugs | 113 | 105 |
| ArchUnit 違反 | 未導入 | 0 |

| モジュール | JUnit 変更前 → 変更後 | 変更後の行カバレッジ | 変更後の分岐カバレッジ | SpotBugs 変更前 → 変更後 |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 209 → 210 | 90.89%（1,716/1,888） | 84.72%（449/530） | 8 → 8 |
| ha-db | 60 → 62 | 46.13%（256/555） | 87.18%（68/78） | 0 → 0 |
| ha-business | 270 → 266 | 90.33%（1,887/2,089） | 94.06%（269/286） | 32 → 26 |
| ha-api | 28 → 44 | 100.00%（113/113） | 100.00%（15/15） | 0 → 0 |
| ha-dashboard | 144 → 161 | 97.27%（1,426/1,466） | 86.69%（215/248） | 1 → 1 |
| ha-root | 146 → 149 | 97.14%（1,156/1,190） | 84.13%（106/126） | 46 → 44 |
| ha-batch | 65 → 66 | 91.02%（770/846） | 87.38%（90/103） | 26 → 26 |

新規の静的解析指摘は 0 件。ニュース DTO とグラフの可変データの参照公開、メモの不要なボックス化を解消し、該当する 8 件だけを既知指摘一覧から削除した。品質基準、除外、テストの実行条件は変更していない。

### 追加検証と範囲

- 設計書サイトのテストは `npm --prefix ha-docs test` で 13 件成功。
- 専用 MySQL と OpenAPI は `mvn -f ha-pom/pom.xml -pl :ha-api -am test -P local -Dgroups=integration -Dha.mysql.integration=true` で実行。Mapper 15 件、永続化 4 件、アカウント回復 7 件、API 契約 2 件の計 28 件が成功し、スキップは 0 件。
- Dashboard は `npm --prefix ha-dashboard run test:e2e` で検証し、CSV の処理順修正後も `DashboardPlaywrightIT` を再実行した。Chromium、Firefox、WebKit の 3 種類と画面幅 3 種類を含む Playwright 117 件が成功した。
- 作業ディレクトリで Maven の clean が途中停止し、増分ビルドで古いクラスが混入したため、最終検証は標準・結合・ブラウザーでそれぞれ出力先を分離した。対象ソースとビルド入力の一致を確認し、設定や検証条件を変更せずに実行した。CSV の回帰では、利用者の取得が失敗した場合の例外と、全明細の変換が終わるまで送信を開始しない順序を維持した。
- AWS の実サービス、本番 DB、本番デプロイは対象外。外部通信はテスト用の代替を使用した。管理 API の README は実装・OpenAPI と同じ `/api/root/top/account` に訂正した。
- [Dashboard の既知差異](../../01_requirements/01_dashboard/要件定義書.md) は、一括登録エラーの行番号表示、登録時の確認パスワード照合、カロリー計算で体重欄にも身長を送る動作。[管理 API の既知差異](../../01_requirements/05_root/要件定義書.md) は、画面と API の権限制御範囲、タグ編集、ジョブ履歴の OpenAPI 記載。[一般 API の既知差異](../../01_requirements/02_api/要件定義書.md) はヘルスチェックの 406 応答。業務仕様と公開契約を維持するため、本件ではこれらの動作を変更していない。
