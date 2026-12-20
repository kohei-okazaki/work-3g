# Mapper の利用調査と削除範囲

## 判定方法

[変更前](https://github.com/kohei-okazaki/work-3g/tree/5329e4834fb5b956cdc23ca41d77dccbd666c7b6/ha-db) の Java ソースと一致する検証済みビルドを使用。全7モジュールの本体・テストの class ファイルから Mapper へのメソッド参照を型とメソッド名で抽出し、ソースの呼び出し、設定、文字列による参照と照合した。

- [Mapper](../../../../ha-db/src/main/java/jp/co/ha/db/mapper/) と [XML](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/) の namespace、ステートメント ID、resultMap、include、selectKey を照合した。削除候補を参照するネストした検索や別 XML はない。
- [Batch](../../../../ha-batch/src/main/java/jp/co/ha/batch/) は基底 Reader の getQueryId と個別の setQueryId を追跡。6 Reader が使用する4つの SQL ID を維持する。
- [DbConfig](../../../../ha-db/src/main/java/jp/co/ha/db/config/DbConfig.java) の MapperScan はインターフェースを登録する。[DataBaseCommonAspect](../../../../ha-db/src/main/java/jp/co/ha/db/aspect/DataBaseCommonAspect.java) は注釈に応じた処理を担当する。削除候補の ID を選択する AOP、設定、リフレクション呼び出しは確認されなかった。
- テストだけからの呼び出しは本体の利用に数えない。業務コードから呼び出す Service 自体の廃止判断は対象外。DB 移行は不要。切り戻す場合はインターフェース、XML、関連テストを同時に戻す。

## テーブル別 Mapper に残す汎用操作（41件）

表の呼び出し元は [ha-business の CRUD 実装](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/) にある。countByExample は件数、selectByExample は対象条件を付けた検索、selectByPrimaryKey は利用者単位のファイル設定取得に使用する。NewsInfo の物理削除は既存の削除 Service が参照する。管理画面での論理削除は部分更新を使用する。

insert は明示した全列を渡すため、NULL と列省略による DB デフォルト値の違いを保つ。updateByPrimaryKey は NULL を含む全列更新、updateByPrimaryKeySelective は設定した列だけの更新に使用する。両方を使う User では用途を分けたままにする。

| Mapper | 維持する汎用メソッド | 呼び出し元 |
| --- | --- | --- |
| ApiLogMapper | countByExample、insert、selectByExample | ApiLogSearchServiceImpl、ApiLogCreateServiceImpl |
| BmiRangeMtMapper | selectByExample | BmiRangeMtSearchServiceImpl |
| HealthInfoFileSettingMapper | insert、selectByPrimaryKey、updateByPrimaryKey | HealthInfoFileSettingCreateServiceImpl、HealthInfoFileSettingSearchServiceImpl、HealthInfoFileSettingUpdateServiceImpl |
| HealthInfoMapper | countByExample、insert、selectByExample、updateByPrimaryKeySelective | HealthInfoSearchServiceImpl、HealthInfoCreateServiceImpl、HealthInfoUpdateServiceImpl |
| InquiryManagementMapper | countByExample、insert、updateByPrimaryKeySelective | InquiryManagementSelectServiceImpl、InquiryManagementCreateServiceImpl、InquiryManagementUpdateServiceImpl |
| InquiryStatusMtMapper | selectByExample | InquiryStatusMtSearchServiceImpl |
| InquiryTypeMtMapper | selectByExample | InquiryTypeMtSearchServiceImpl |
| NewsInfoMapper | countByExample、deleteByPrimaryKey、insert、selectByExample、updateByPrimaryKeySelective | NewsInfoSearchServiceImpl、NewsInfoDeleteServiceImpl、NewsInfoCreateServiceImpl、NewsInfoUpdateServiceImpl |
| RootLoginInfoMapper | insert、selectByExample、updateByPrimaryKeySelective | RootLoginInfoCreateServiceImpl、RootLoginInfoSearchServiceImpl、RootLoginInfoUpdateServiceImpl |
| RootRoleMtMapper | selectByExample | RootRoleMtSearchServiceImpl |
| RootUserNoteInfoMapper | countByExample、insert、selectByExample、updateByPrimaryKeySelective | RootUserNoteInfoSearchServiceImpl、RootUserNoteInfoCreateServiceImpl、RootUserNoteInfoUpdateServiceImpl |
| RootUserRoleDetailMtMapper | insert | RootUserRoleDetailMtCreateServiceImpl |
| RootUserRoleMngMtMapper | insert | RootUserRoleMngMtCreateServiceImpl |
| UserHealthGoalMapper | insert、selectByExample、updateByPrimaryKey | UserHealthGoalCreateServiceImpl、UserHealthGoalSelectServiceImpl、UserHealthGoalUpdateServiceImpl |
| UserMapper | countByExample、insert、selectByExample、updateByPrimaryKeySelective、updateByPrimaryKey | UserSearchServiceImpl、UserCreateServiceImpl、UserUpdateServiceImpl |
| UserRecoveryTokenMapper | insert、selectByExample | UserRecoveryTokenCreateServiceImpl、UserRecoveryTokenSearchServiceImpl |

## 用途別の5件と custom の34件

| Mapper | メソッド | 呼び出し元 |
| --- | --- | --- |
| ApiLogMapper | selectByRegDate | DailyApiLogReader |
| AccountRecoveryMapper | findByAddress、findActiveAccount、lockActiveAccount、findLoginVersion、findCurrentVersion、findValidTokenByDigest、findValidToken、lockToken | AccountRecoverySearchServiceImpl |
| AccountRecoveryMapper | insertToken | AccountRecoveryCreateServiceImpl |
| AccountRecoveryMapper | resetPassword、consumeToken、revokeUnsentToken | AccountRecoveryUpdateServiceImpl |
| AccountRecoveryMapper | deleteExpiredTokens | AccountRecoveryDeleteServiceImpl |
| CompositeHealthInfoMapper | selectByPrimaryKey、selectAll | HealthInfoSearchServiceImpl |
| CompositeInquriyMapper | selectAll | InquiryManagementSelectServiceImpl |
| CompositeRootUserInfoMapper | selectBySeqRootLoginInfoId | RootLoginInfoSearchServiceImpl |
| CompositeUserMapper | selectByPrimaryKey、selectAll | UserSearchServiceImpl |
| CompositeUserMapper | selectAnalysisTarget | DailyUserReader |
| CustomJobMapper | selectPageable、count | BatchJobSearchServiceImpl |
| CustomJobMapper | selectByCreateTime | DailyBatchLogReader |
| DataPurgeMapper | deleteExpired | DataPurgeTasklet |
| RecoveryMailMapper | enqueue、countAttempt | AccountRecoveryCreateServiceImpl |
| RecoveryMailMapper | lockNextRequest、getAttempts | AccountRecoverySearchServiceImpl |
| RecoveryMailMapper | markSending、retry | AccountRecoveryUpdateServiceImpl |
| RecoveryMailMapper | deleteRequest、deleteExpiredSending、deleteExpiredPending、deleteExpiredThrottle | AccountRecoveryDeleteServiceImpl |
| HealthInfoMapper | selectByHealthInfoRegDate | DailyHealthInfoReader、HealthInfoMigrateReader、MonthlyHealthInfoSummaryReader |
| HealthInfoMapper | selectDailyHealthInfoCounts | HealthInfoSearchServiceImpl |
| RootUserRoleDetailMtMapper | deleteByRoleManagementId | RootUserRoleDetailMtDeleteServiceImpl |
| UserMapper | selectUserByRegDate | UserSearchServiceImpl |

## 削除対象

16表で共通だった以下の9種のうち、上の汎用操作表にない組み合わせを削除した。deleteByExample、updateByExample、updateByExampleSelective は [#1333](../1333/plan.md) で廃止済み。

| 汎用操作 | 削除 | 維持 |
| --- | ---: | ---: |
| countByExample | 10 | 6 |
| deleteByPrimaryKey | 15 | 1 |
| insert | 4 | 12 |
| insertSelective | 16 | 0 |
| selectByExampleWithRowbounds | 16 | 0 |
| selectByExample | 4 | 12 |
| selectByPrimaryKey | 15 | 1 |
| updateByPrimaryKeySelective | 10 | 6 |
| updateByPrimaryKey | 13 | 3 |
| 合計 | 103 | 41 |

InquiryManagement、RootUserRoleDetailMt、RootUserRoleMngMt の BaseResultMap と Base_Column_List を削除した。後者2表と HealthInfoFileSetting は Example_Where_Clause も不要となった。InquiryManagement の同条件は件数取得で使う。
