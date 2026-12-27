# Mapper の利用目的と統合先（Issue #1338）

## 汎用検索の移行

[検索サービス](https://github.com/kohei-okazaki/work-3g/tree/0e116764e0edda1c89d3aa03cecc93a64b523f17/ha-business/src/main/java/jp/co/ha/business/db/crud/read/impl) の呼び出しと [Mapper XML](https://github.com/kohei-okazaki/work-3g/tree/0e116764e0edda1c89d3aa03cecc93a64b523f17/ha-db/src/main/resources/jp/co/ha/db/mapper) を照合した。13テーブルの `selectByExample` 12件、`countByExample` 6件と、結合一覧の `selectAll` 3件が Example を受け取っていた。各検索の未削除条件を SQL に定義する。

| 呼び出し元 | Mapper | 用途別メソッドと条件 |
| --- | --- | --- |
| ApiLogSearchServiceImpl | ApiLogMapper | findActive で通信ログ一覧、countActive で全件または ID 指定の件数 |
| BmiRangeMtSearchServiceImpl、RootRoleMtSearchServiceImpl | BmiRangeMtMapper、RootRoleMtMapper | findActive でキャッシュに格納する有効マスタを取得 |
| HealthInfoSearchServiceImpl | HealthInfoMapper | findActiveInPeriod は利用者省略可、countActiveInPeriod は利用者必須。findActiveByIdAndUser は両 ID が必須。countActive は指定した ID で絞る。findActiveBySeqUserId、findLatestActiveBySeqUserId、findPreviousActiveBySeqUserId は本人の一覧、最新、指定 ID より前の記録 |
| InquiryManagementSelectServiceImpl | InquiryManagementMapper | countActive は全件または ID 指定。countActiveByStatuses は指定状態の件数。状態配列が null のときは全件、空配列は0件 |
| InquiryStatusMtSearchServiceImpl、InquiryTypeMtSearchServiceImpl | InquiryStatusMtMapper、InquiryTypeMtMapper | findActive で状態・種別を指定順に取得 |
| NewsInfoSearchServiceImpl | NewsInfoMapper | findActiveById、findActive、countActive でお知らせの個別検索、一覧、件数 |
| RootLoginInfoSearchServiceImpl | RootLoginInfoMapper | findActiveById で管理者情報を検索 |
| RootUserNoteInfoSearchServiceImpl | RootUserNoteInfoMapper | findActiveById でメモを取得。findActiveByLoginId で管理者を指定。countActive は全件または管理者別 |
| UserHealthGoalSelectServiceImpl | UserHealthGoalMapper | findActiveBySeqUserId で本人の有効目標を1件取得 |
| UserSearchServiceImpl | UserMapper | findActiveById、countActive、findApiUsableById で ID 検索、件数、当日を含むパスワード期限判定。findActiveByMailAddress、countActiveByMailAddress には暗号化した値を渡す |
| UserRecoveryTokenSearchServiceImpl | UserRecoveryTokenMapper | findActiveByUserAndToken で本人、トークン、発行時刻の下限超過を照合 |

## 結合検索と更新・削除

[DB 規約](../../../../.agents/guidelines/database.md) に従い、主テーブル単位で24の Mapper を19に統合する。SQL の呼び出し順とトランザクション制御はサービスや Step に残す。

| 旧 Mapper | 統合先と利用目的 |
| --- | --- |
| CompositeHealthInfoMapper、CompositeUserMapper | HealthInfoMapper と UserMapper の findActiveDetail、findActiveDetails。健康情報詳細は所有者も照合する。DailyUserReader の selectAnalysisTarget は UserMapper に移す |
| CompositeInquriyMapper、CompositeRootUserInfoMapper | InquiryManagementMapper.findActiveDetails で状態・種別を結合。RootLoginInfoMapper.findActiveWithRoles で権限を順序どおり取得 |
| CustomJobMapper | BatchJobExecutionMapper に集約。BatchJobSearchServiceImpl の selectPageable と count は実行単位、DailyBatchLogReader の selectByCreateTime は日次分析用 |
| AccountRecoveryMapper、RecoveryMailMapper | AccountRecovery の各 CRUD サービスから UserMapper、UserRecoveryTokenMapper、UserRecoveryMailRequestMapper、UserRecoveryThrottleMapper を呼ぶ。回復先の厳密比較、二重発行・消費の防止、送信依頼の SKIP LOCKED、試行回数の加算を維持 |
| DataPurgeMapper | DataPurgeTasklet が user と api_log を振り分け、UserMapper または ApiLogMapper の deleteExpired に日時を渡す。対象は論理削除済みで更新日時が基準日時以前の行 |

[従来の登録・更新・削除](../1335/plan.md) はすでに主キーや権限管理 ID に限定されている。ファイル設定の主キー検索、登録時の採番、全列・部分更新、権限の管理・明細登録、明細の一括削除、日次読取と日別集計は引き続き既存メソッドを使う。

## 取得結果と条件

回復処理、結合、集計には必要な列を受け取る既存の結果型を再利用する。単表で既存の Entity を返すサービスは暗号化処理や更新処理との互換性を保つ。結果型と検索キーのパッケージ整理は #1340 で扱う。Example の廃止に伴い、[SortColumns](../../../../ha-db/src/main/java/jp/co/ha/db/condition/SortColumns.java) に8テーブルの列・方向の検証とページ検索時の主キー順補完を残す。
