# #1395 作業と検証結果

[受入条件](spec.md) · [実装計画](plan.md)

- [x] AC-01〜06　既存画面、Top・通知・一覧 API、Mapper と DB 定義を調査し、再利用箇所を決定
- [x] AC-01〜03・06　ha-db の Mapper、集計・最新行 SQL と専用 MySQL テスト
- [x] AC-01〜04・06　ha-business の集計、ha-root-api の Top、認可、[契約](../../03_design/05_rootapi/openapi.yaml)とテスト
- [x] AC-01〜05　ha-root-front の運用概要、グラフ、通知共有、サイドバー、問い合わせ更新、単体テスト
- [x] AC-01〜06　設計書・追跡表と README の更新、リンク・生成物検証
- [x] AC-01〜06　Java 全体、管理画面の標準検証とビルド・静的生成
- [x] AC-01〜06　Playwright によるモックと管理 API の結合確認

## SQL と実行計画

AC-01〜03・06 は[専用 DB のテスト](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java)と [SQL の契約](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/OperationSummarySqlTest.java)で確認した。MySQL 9.7.4 の専用コンテナに Flyway 11本を適用し、DB 結合テスト23件が成功した。日付境界、HTTP 399・400・499・500・599・600・未確定、削除済み、同日時、再実行、実行中と最大5件を含む。JDBC で挿入したテスト行も確実にロールバックするようにした。

別の隔離 DB で既存索引を確認し、主要テーブル各1,000行、ジョブインスタンス100行、問い合わせ状態マスタ3行の架空データで MyBatis が生成した SQL 11 本に `EXPLAIN FORMAT=TRADITIONAL` を実行した。

| 対象 | 計画 |
| --- | --- |
| 5指標 | 各主表を全表走査。DB で COUNT を実行 |
| 日別3種 | 健康情報は IDX_HEALTH_INFO_USER_ACTIVE_DATE の全索引走査、一般利用者と API 通信は全表走査。いずれも一時表と filesort を使用 |
| 最新の問い合わせ | 問い合わせを全表走査し、状態マスタにハッシュ結合。日時・ID 順に filesort |
| 直近のジョブ実行 | インスタンスを全表走査し、実行を JOB_INSTANCE_EXECUTION_FK で参照。開始日時・実行 ID 順に filesort |
| 最新の API エラー | 通信ログを全表走査し、送信日時・ログ ID 順に filesort |

既存の登録推移は全期間の集計を再結合していた。対象月の未削除行だけを1回集計する形に変更した。新しい取得処理は行数に応じた個別照会を行わず、件数・日別集計と最新各5件だけを転送する。実運用のデータ量、選択率、更新負荷は未計測。小規模データの実行計画だけでは追加索引の効果を判断できないため、索引は追加していない。データ増加時は日時と削除条件、並び順を含む索引の効果を実データに近い分布で再評価する。

## ブラウザーでの表示確認

AC-02・03・05 は静的生成した管理画面と模擬応答を使い、Chromium で幅 320、375、599、600、959、960、1279、1280、1440 px を確認した。明暗両テーマでページ全体の横スクロールや数値・項目名の見切れがなく、棒グラフと日別表から値を確認できた。

- [モックの Playwright](../../../../ha-root-front/tests/e2e/admin.e2e.mjs) は18件成功。各一覧への遷移、グラフごとの月切り替え、手動更新、再試行、通知の重複防止と状態変更後の同期、権限不足、ログアウトを確認した。
- [管理 API との HTTP 結合](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/RootSessionPlaywrightIT.java) は Chromium で1件成功。専用 MySQL に架空のデータを登録し、[ブラウザー](../../../../ha-root-front/tests/local/session.e2e.mjs)でログイン後の5指標、通知、3グラフ、最新3欄、通信ログ一覧の599、セッション復元、CSRF とログアウトを確認した。運用概要・通知・通信ログは Spring Boot から実際の Mapper を通した。管理者検索、一般利用者の一覧・編集、外部通知はテスト用の代替を使用した。

## 設計・実装の差異と対応

- 既存の登録推移は削除行を除外する SQL と OpenAPI の説明に差異があったため、5.9.1〜3 の記載を実装に合わせた。追跡表で前フェーズの対応が集計に反映されていなかったため、要件行に合わせて件数も再集計した。
- [通信ログ一覧](../../03_design/05_rootapi/設計書_5.4.API通信情報一覧取得API.md)で HTTP 399・499・599 が列挙型に変換できず、調査先が 500 になることを[一覧のテスト](../../../../ha-root-api/src/test/java/jp/co/ha/root/contents/RootPagedApiTest.java)で再現した。100〜599 の数値と未確定の null を返し、範囲外は引き続き異常応答とした。修正後は一覧21件、運用概要15件、契約7件、HTTP 結合1件が成功した。これらの件数は各検証の再実行分を含むので合算しない。

## テストと設計の照合

| 受入条件 | 検証対象 | 結果 |
| --- | --- | --- |
| AC-01〜05 | [取得・表示](../../../../ha-root-front/tests/nuxt/top.test.mjs)、[通知の共有](../../../../ha-root-front/tests/nuxt/inquiryNotice.test.mjs)、[問い合わせ更新](../../../../ha-root-front/tests/nuxt/inquiry.test.mjs) | 管理画面全体で Vitest 235件成功、失敗・スキップ0。行96.25%、分岐91.57%。ESLint、型検査、ローカルビルド、静的生成12ルートが成功 |
| AC-01〜04・06 | [権限と認証](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/WebSecurityConfigTest.java)、[応答](../../../../ha-root-api/src/test/java/jp/co/ha/root/contents/top/controller/TopApiControllerTest.java)、[契約](../../../../ha-root-api/src/test/java/jp/co/ha/root/contents/top/controller/TopOpenApiIntegrationTest.java) | 既存3経路と新規3経路の正常系、通信推移の月不正で契約テスト7件成功。未認証・権限不足は認証チェーンで確認 |
| AC-01〜06 | [詳細設計](../../03_design/機能一覧.md)・[追跡表](../../01_requirements/要件トレーサビリティ.md) | HA Docs 単体42件、静的生成208ルート、生成物テスト5件が成功。5.9.4〜6 の配信先と OpenAPI の参照を確認 |
| AC-01〜04・06 | [専用 MySQL と API 契約](../1275-phase2/plan.md) | integration タグの45件成功、失敗・スキップ0。DB 23件、業務層12件、管理 API の契約7件、一般 API の契約3件。上記の契約7件と DB 23件を含む |

管理 API と業務層の検証ではローカルの通常の出力先でコンパイル済みクラスの競合が発生したため、同じソースを専用の作業ディレクトリに複製し、変更ファイルのハッシュを照合した。標準検証は `target/1395-java`、結合検証は `target/1395-http` に分けた。各モジュールのテスト結果はその下の `target/surefire-reports`、標準検証のカバレッジは `target/site/jacoco` にある。Flyway が検証済みとする MySQL 9.4 より新しい 9.7.4 を使用した際に警告が出た。既存バージョンを維持してマイグレーションと結合テストを確認した。

## 標準検証

共通モジュールを変更したため、管理 API を含む `bash ha-tools/scripts/verification/java.sh --all` を実行した。終了コード0、JUnit 1,197件成功、失敗・スキップ0。7モジュールのアーキテクチャテスト19件を含む。JaCoCo は既存基準を満たし、Checkstyle の指摘0件、SpotBugs の新規指摘0件、既知99件。結果は各モジュールの `target/checkstyle-result.xml` と `target/spotbugsXml.xml` で確認した。

| モジュール | 成功 | 行 | 分岐 | SpotBugs 既知 |
| --- | ---: | ---: | ---: | ---: |
| ha-db | 99 | 99.04% | 100% | 0 |
| ha-business | 315 | 89.97% | 95.46% | 24 |
| ha-root-api | 184 | 97.01% | 87.13% | 40 |
| ha-common | 226 | 90.77% | 85.79% | 8 |
| ha-api | 62 | 100% | 100% | 0 |
| ha-dashboard | 243 | 97.85% | 88.56% | 1 |
| ha-batch | 68 | 91.27% | 87.38% | 26 |

初回の DB カバレッジ不足には新しい取得結果の契約検証を追加した。SpotBugs が指摘した業務サービスの依存の公開範囲と応答項目の読み出し方法を修正し、全件を再実行した。既知指摘一覧と品質基準は変更していない。

管理画面は `npm ci` 後、`frontend.sh`、`build:local`、`generate:local`、`test:e2e` を確認した。初回の Nuxt テストで他ビルドと並行した際に起動が制限時間を超えた。ワーカー数を2にして全件成功した。タイムアウトと品質基準は変更していない。生成時にはチャンクサイズと Nitro の cache-driver、HA Docs の CSS 設定の非推奨警告が残る。

管理画面と標準検証に含まれる ha-dashboard で `npm audit --json --audit-level=high` を実施した。両方とも終了コード0、Critical・High・Moderate・Low・Info は各0件、重要度不明や例外なし。ローカルレポートは `target/1395-audit/ha-root-front.json` と `target/1395-audit/ha-dashboard.json`。依存関係とバージョンの変更はない。
