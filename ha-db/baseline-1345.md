# ha-db 最適化前の調査と比較基準

[親 Issue #1332](https://github.com/kohei-okazaki/work-3g/issues/1332) の Phase 0（[#1345](https://github.com/kohei-okazaki/work-3g/issues/1345)）。2026-12-17 JST、`feature/version1.0.0` の `b871d3bad313ffc6db08d1b3171222642d85e055`。作業ツリーに規約の編集と対象外のインフラ資料あり。Java、Mapper XML、DDL、テスト、POM、品質設定はこのコミットと同一。

## 規約と現状の区別

- [Spring 規約](../.agents/guidelines/spring.md) が業務の呼び出し順序、Service と実装の配置、テストの配置を管理する。CRUD 専用パッケージからしか Mapper を使えないという旧制約を解消した。Maven の依存先は [構成図](../ARCHITECTURE.md) で確認する。
- [DB 規約](../.agents/guidelines/database.md) に Mapper の選定、型の使い分け、SQL の独立性と安全性を集約した。回復・結合という分類で専用 Mapper を推奨していた記述は、[README](README.md) の現状説明と移行方針に分けた。
- Java モジュール直下の個別指示は [ha-db](AGENTS.md) のみ。ルートと合わせて参照先を整理した。Java 共通規約、Spring 開発・品質検証の両 Skill、.codex/rules の実行制御は維持する。既存の Key 等も引き続き検査する。

## コード量と構造

リポジトリの [ha-db/src](https://github.com/kohei-okazaki/work-3g/tree/b871d3bad313ffc6db08d1b3171222642d85e055/ha-db/src) のみ。main と test を分け、拡張子ごとに再帰列挙し、各ファイルの空行・コメント・末尾改行のない最終行を含む物理行を合算した。POM、target、設定用 properties と移行 SQL（6 ファイル、496 行）は合計外。XML は mybatis-config.xml を含む。

| 範囲 | ファイル | 行 |
| --- | ---: | ---: |
| main Java | 86 | 34,684 |
| main XML | 24 | 4,881 |
| 本体計 | 110 | 39,565 |
| test Java（test XML は 0） | 9 | 1,418 |
| 合計 | 119 | 40,983 |

| 本体の計測単位 | 件数 |
| --- | ---: |
| entity 直下のテーブル対応 Entity | 16 |
| Key（直下 16、custom 1） | 17 |
| Example（テーブル別 16、BaseExample 1） | 17 |
| 内部クラス GeneratedCriteria / Criteria / Criterion | 16 / 16 / 16 |
| condition / dto 直下の型 | 0 / 0 |
| entity.custom の型（Key 1 と record 3 を含む） | 10 |
| Mapper インターフェース（テーブル別 16、custom 8） | 24 |
| うち機能・運用別（回復 2、パージ 1、ジョブ 1） | 4 |
| Mapper メソッド（直下 196、custom 34） | 230 |
| Mapper XML | 23 |
| XML ステートメント（select 88、insert 35、update 69、delete 37） | 229 |
| Provider を含む SQL エントリー総数 | 230 |
| sql / include / うち入れ子 / 別 XML 参照 | 51 / 152 / 1 / 0 |

型はパッケージと宣言で数え、内部クラスは指定の3種類のみ別計上。機能・運用別はテーブルに対応せず業務や運用目的で分けたもの。うち単一表操作を振り分ける候補は回復2件とパージ1件。結合結果別の Composite 4件は別分類とした。Mapper はインターフェース自身の宣言メソッドを数え、内部 SqlProvider の実装メソッドを除外した。XML は mapper 直下の4種の要素を数え、namespace と id を Java 側と照合した。XML を持たない deleteExpired を別に加えた。

## Mapper の移行候補

[Java](https://github.com/kohei-okazaki/work-3g/tree/b871d3bad313ffc6db08d1b3171222642d85e055/ha-db/src/main/java/jp/co/ha/db/mapper) と [XML](https://github.com/kohei-okazaki/work-3g/tree/b871d3bad313ffc6db08d1b3171222642d85e055/ha-db/src/main/resources/jp/co/ha/db/mapper) の対応単位で記載。移行時は同名・同目的メソッドと呼び出し元を再確認する。結合 SQL は一体で維持し、同名の主キー検索とは結果型と取得目的を区別する。

| 対象クラス・ファイル | 問題点 | 対応方針 | 担当 Issue |
| --- | --- | --- | --- |
| AccountRecoveryMapper | USER 操作が UserMapper と分散 | findByAddress、findActiveAccount、lockActiveAccount、findLoginVersion、findCurrentVersion、resetPassword を UserMapper へ。世代照合と行ロックを維持 | #1338 |
| 同上 | USER_RECOVERY_TOKEN 操作も混在 | insertToken、findValidTokenByDigest、findValidToken、lockToken、consumeToken、revokeUnsentToken、deleteExpiredTokens を UserRecoveryTokenMapper へ | #1338 |
| RecoveryMailMapper | メール要求と試行制限を同居 | enqueue、lockNextRequest、markSending、retry、deleteRequest、deleteExpiredSending、deleteExpiredPending を UserRecoveryMailRequestMapper へ。SKIP LOCKED を維持 | #1338 |
| 同上 | USER_RECOVERY_THROTTLE の単表操作 | countAttempt、getAttempts、deleteExpiredThrottle を UserRecoveryThrottleMapper へ。加算の原子性を維持 | #1338 |
| DataPurgeMapper.java | deleteExpired が USER と API_LOG の削除を切替 | UserMapper と ApiLogMapper に削除 SQL を置き、呼び出し側で選択。許可キー、論理削除済み条件、更新日時上限を維持 | #1334 で入力確認、#1338 で統合 |
| CompositeHealthInfoMapper | BMI 範囲を付加する健康情報検索 | selectByPrimaryKey、selectAll を HealthInfoMapper へ | #1338 |
| CompositeInquriyMapper（現行の綴り） | 状態・種別を付加する問い合わせ検索 | selectAll を InquiryManagementMapper へ | #1338 |
| CompositeRootUserInfoMapper | ログイン情報と権限の4表結合 | selectBySeqRootLoginInfoId を RootLoginInfoMapper へ。権限の複数行と順序を維持 | #1338 |
| CompositeUserMapper | 利用者に設定・目標を付加 | selectByPrimaryKey、selectAll、selectAnalysisTarget を UserMapper へ | #1338 |
| CustomJobMapper | Batch 管理表の結合検索と単表 count | 標準機能を確認し、残る selectPageable、selectByCreateTime、count は BATCH_JOB_EXECUTION を軸に mapper 直下へ。専用化時は理由を明記 | #1338 |
| テーブル別16 Mapper と XML | 各12種の汎用メソッド。空条件の更新・削除、RowBounds、不要な共通化を点検 | deleteByExample、updateByExample、updateByExampleSelective の48定義を先に確認。直接・間接参照を追い未使用分を削除。利用中のページングと固定条件を順に移行 | #1333、#1335、#1339、#1338 |
| 16 XML と CompositeHealthInfo、CompositeInquriy、CompositeUser の各 Mapper XML | 文字列展開は criterion.condition 128、orderByClause 35、limit 4。件数だけでは入力経路の安全性は判定できない | 条件生成元とソート許可リストを確認。ApiLog、HealthInfo、NewsInfo、RootUserNoteInfo の limit をバインド | #1334 |

## 型の移行候補

| 対象クラス・ファイル | 問題点 | 対応方針 | 担当 Issue |
| --- | --- | --- | --- |
| entity 直下の16組の Entity と Key | 単一 ID の継承 | 主キーを Entity へ移し、下記の派生型も同時にコンパイル可能にする | #1336 |
| BaseExample、16 Example と内部条件型 | entity に検索条件が混在。Composite 系の selectAll も参照 | 固定条件移行後、必要なページ・ロック・ソート条件のみ condition へ | #1338 → #1337 |
| CompositeHealthInfo、CompositeInquiry、CompositeRootUserInfo、CompositeUser | 結合結果を entity.custom に配置し Key を継承 | dto へ。setter、暗号化・復号、マッピングの互換性を確認 | #1336、#1340 |
| CompositeHealthInfoKey | 健康情報 ID と利用者 ID を保持 | DTO に統合を検討。所有者 ID を落とさない | #1340 |
| CompositeMonthlyRegData、CustomJobData | 日別集計とジョブ投影 | dto へ。利用側の変更有無を確認して record を判断 | #1340 |
| RecoveryAccount、RecoveryToken、RecoveryMailRequest | 回復用の部分取得 record | dto へ。既存の constructor マッピングを追随 | #1340 |

entity.custom にテーブル全体を表す型や検索条件専用型は見当たらない。回復用の追加列は [V1.0.4](src/main/resources/db/migration/V1.0.4__account_recovery.sql) と照合し、移行時に汎用更新で上書きしない。

## SQL フラグメントの参照関係

XML の各 sql を namespace と id で識別し、全 include の refid を同一 namespace または完全修飾名で解決。参照元は直近のステートメントまたは sql。動的分岐内も記述1か所を1件とし、展開後の重複は数えない。下表の最初の3行は [README の16表](https://github.com/kohei-okazaki/work-3g/blob/b871d3bad313ffc6db08d1b3171222642d85e055/ha-db/README.md) の全 Mapper XML に共通。残りは [AccountRecoveryMapper.xml](https://github.com/kohei-okazaki/work-3g/blob/b871d3bad313ffc6db08d1b3171222642d85e055/ha-db/src/main/resources/jp/co/ha/db/mapper/custom/AccountRecoveryMapper.xml) の独自定義。

| 廃止候補 | 定義 | 直接参照 | 参照元 ID | 担当 Issue |
| --- | ---: | ---: | --- | --- |
| Example_Where_Clause | 16 | 64 | selectByExample、selectByExampleWithRowbounds、countByExample、deleteByExample | #1337 |
| Update_By_Example_Where_Clause | 16 | 32 | updateByExample、updateByExampleSelective | #1337 |
| Base_Column_List | 16 | 48 | selectByExample、selectByExampleWithRowbounds、selectByPrimaryKey | #1337 |
| activeAccount | 1 | 3 | findByAddress、findActiveAccount、lockActiveAccount | #1338 |
| selectToken | 1 | 3 | findValidTokenByDigest、findValidToken、lockToken | #1338 |
| newUnconsumedToken | 1 | 2 | selectToken、consumeToken | #1338 |

入れ子は3検索 → selectToken → newUnconsumedToken の内側1か所。consumeToken は直接参照。インライン化時はダイジェスト、未消費、論理削除、利用者、期限、ロックの各条件を元の SQL ごとに照合する。別 XML 参照・未解決・参照ゼロの定義は各0件。呼び出し元の業務利用有無は別途 #1335 で確認する。

## 品質検証

Windows 11 amd64、Git Bash、UTF-8、Amazon Corretto 25.0.2、Maven 3.9.11、Spring Boot 4.2.0、MyBatis 3.6.0、JaCoCo 0.8.14。WSL の JAVA_HOME が無効だったため Windows の JDK を使用した。リポジトリルートから次の順で実行し、2回目の clean 前に ha-common と ha-db の標準レポートを退避した。

```bash
bash ha-tools/scripts/verification/java.sh --all
# 診断出力付き再実行
bash ha-tools/scripts/verification/java.sh --verbose --all
# 専用 MySQL
mvn -f ha-pom/pom.xml -pl :ha-db -am clean test -P local -Dgroups=integration
```

標準検証は local,ci-quality の clean verify（!integration）。[検証手順](../ha-docs/verification.md) に従い、各 target の surefire-reports/TEST-*.xml の tests、failures + errors、skipped を合算。site/jacoco/jacoco.xml の report 直下の counter を実行済み / 対象（covered + missed）で表示し、全体も分子と分母を合算。CS は checkstyle-result.xml の error、SB は spotbugsXml.xml の BugInstance を数えた。親 POM はコード集計外。

| モジュール | JUnit | 失敗 | スキップ | 行 | 分岐 | メソッド | クラス | 未実行行 | CS | SB |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| ha-common | 208 | 0 | 0 | 1,704/1,869 (91.17%) | 433/506 (85.57%) | 487/524 (92.94%) | 96/96 (100.00%) | 165 | 0 | 8 |
| ha-db | 53 | 0 | 0 | 843/4,843 (17.41%) | 103/261 (39.46%) | 426/2,409 (17.68%) | 108/111 (97.30%) | 4,000 | 0 | 0 |
| ha-business | 263 | 0 | 0 | 1,983/2,149 (92.28%) | 252/262 (96.18%) | 724/842 (85.99%) | 156/159 (98.11%) | 166 | 0 | 32 |
| ha-root | 145 | 0 | 0 | 1,324/1,361 (97.28%) | 124/148 (83.78%) | 502/525 (95.62%) | 112/112 (100.00%) | 37 | 0 | 46 |
| ha-api | 28 | 0 | 0 | 71/71 (100.00%) | 11/11 (100.00%) | 17/17 (100.00%) | 5/5 (100.00%) | 0 | 0 | 0 |
| ha-dashboard | 127 | 0 | 0 | 1,286/1,318 (97.57%) | 183/213 (85.92%) | 295/307 (96.09%) | 42/42 (100.00%) | 32 | 0 | 1 |
| ha-batch | 59 | 0 | 0 | 749/840 (89.17%) | 82/96 (85.42%) | 186/216 (86.11%) | 50/58 (86.21%) | 91 | 0 | 28 |
| 全体 | 883 | 0 | 0 | 7,960/12,451 (63.93%) | 1,188/1,497 (79.36%) | 2,637/4,840 (54.48%) | 569/583 (97.60%) | 4,491 | 0 | 115 |

各 POM の行下限は表の順に 90%、16.4%、89%、96%、99%、96%、88%。全件で下限を満たし、JUnit は 883 件中 883 件成功。Checkstyle（テスト込み）と SpotBugs（本体）は[既知指摘一覧](../ha-tools/config/java-static-analysis-baseline.tsv)との比較で新規0件。ha-dashboard の UserRecoveryController の DLS_DEAD_LOCAL_STORE は一覧に残るが今回の検出には含まれない。比較基準は変更していない。

- 初回 20:34:49 開始、19.28 秒で ha-common の clean が MojoExecutionException で停止。診断ログに詳細原因は残らず、`mvn -B -ntp -f ha-pom/pom.xml -pl :ha-common clean -P local,ci-quality` では再現しなかった。
- 標準検証の再実行は 20:35:36 開始、354.69 秒、終了コード 0。初回の中断分を所要時間に含めない。
- [専用 MySQL](coverage.md) は 20:41:52 開始、37.55 秒、終了コード 0。Testcontainers 2.0.5、mysql:9.7.4、Flyway 12.11.0 の MapperMySqlTest は6件全成功、失敗・スキップ各0。標準検証との合計所要時間は392.24秒。別実行のカバレッジは合算しない。

指定の検証に未実行項目はなく、#1333 に着手可能。全モジュールの integration タグや単体・結合の同時計測は今回の比較範囲外。

## 後続 Issue への引き継ぎ

GitHub の #1332～#1346 の本文を照合した。以下は既存 Issue への追記案。各段階でビルドと対象の品質検証を通し、失敗を解消してから次へ進む。前段で消えた SQL は再作業せず、各段階の残存一覧を次に渡す。

| 順 | Phase | Issue | 担当範囲と依存関係 |
| ---: | ---: | --- | --- |
| 1 | 0 | #1345 | 今回の規約・調査・基準値まで |
| 2 | 1 | #1333 | 空条件・無効条件での更新と削除を防止。危険で未使用の処理はここで削除 |
| 3 | 1 | #1334 | 文字列展開と Provider の入力経路を確認し、値のバインドと識別子の制限を優先 |
| 4 | 2 | #1335 | 残る未使用 CRUD、SQL と参照元を失ったフラグメントを削除。Batch の queryId 等も確認 |
| 5 | 2 | #1336 | 残存メソッドの主キー引数と継承を整理。custom 側の継承も切り替える |
| 6 | 2 | #1339 | #1335 後に残る RowBounds を物理ページングへ。安定した順序とページ境界を検証 |
| 7 | 3 | #1338 | 固定条件を用途別に移し、上表の統合と mapper.custom 廃止、独自3定義の展開を担当。移行先で不要になる汎用 SQL を整理 |
| 8 | 3 | #1337 | #1338 後の動的条件を整理。BaseExample、内部型、生成由来48定義の残りを扱い、全 XML を再走査。新たに判明した残存フラグメントもここで解消または承認理由を記録 |
| 9 | 3 | #1340 | entity.custom を廃止し、取得結果と検索条件の配置を確定。record の可否を型ごとに判断 |
| 10 | 4 | #1341 | 残った INSERT の採番と書き戻しを確認し標準化 |
| 11 | 4 | #1342 | 型移行後のエイリアスと設定を確認して YAML に集約 |
| 12 | 4 | #1343 | 設定確定後の依存ツリーと各アプリの起動を確認し不要な依存を整理 |
| 13 | 5 | #1344 | 完成した配置・例外・検証方法に合わせて規約と現状説明の差分だけ更新 |

#1332 の構成図・責務表・custom 維持条件と #1338 の既存 custom 前提を、専用 Mapper も mapper 直下とする方針へ合わせる。#1340 に既存 record の移動も含める。上記の分担で追加 Issue は不要。アプリと ha-business 全体の Service 再配置は別枠の #1346 に残す。

#1332 完了時に同条件で再計測する。SQL 展開による XML 増加は、必要な参照先の減少、条件の追跡しやすさ、責務と実行結果の維持と合わせて評価する。物理行数からトークン削減率は推定しない。
