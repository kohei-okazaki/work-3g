# ha-db の型・メソッド・SQL の差分（#1332）

[成果報告](report.md) と同じ 2 コミットの `ha-db/src/main` を比較した。型名は `jp.co.ha.db.` を省略した。JDK 25 の構文木から型と明示宣言（メソッド名と引数型、コンストラクタは `<init>`）を比較した。戻り値やアノテーションだけの差、暗黙のアクセサ等は含めない。パッケージ移動は旧宣言の消滅と新宣言の追加として扱う。

旧完全修飾名で存在しなくなった型は内部型を含めて 100、旧宣言は 2,350 件。内訳は Example 系 2,002、単一キー 32、旧 entity.custom 110、Mapper と Provider 206。移動・統合を含むので、未使用コードの削除数とは区別する。

## Mapper と SQL

XML の namespace と ID を連結して比較した。同一 ID 27 件、旧 ID のみ 202 件、新 ID のみ 65 件。旧 229 件には XML 外の Provider を含めない。次表の旧 Mapper の各メソッドは同名の旧 SQL ID に対応する。引数の変更だけで ID が残った 2 件と Provider は表の後に示す。

| 旧 Mapper | 廃止・統合した ID |
| --- | --- |
| `mapper.ApiLogMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` |
| `mapper.BmiRangeMtMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insert`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` |
| `mapper.HealthInfoFileSettingMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKeySelective` |
| `mapper.HealthInfoMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey` |
| `mapper.InquiryManagementMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey` |
| `mapper.InquiryStatusMtMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insert`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` |
| `mapper.InquiryTypeMtMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insert`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` |
| `mapper.NewsInfoMapper` | `countByExample`、`deleteByExample`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey` |
| `mapper.RootLoginInfoMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey` |
| `mapper.RootRoleMtMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insert`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` |
| `mapper.RootUserNoteInfoMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey` |
| `mapper.RootUserRoleDetailMtMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` |
| `mapper.RootUserRoleMngMtMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` |
| `mapper.UserHealthGoalMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKeySelective` |
| `mapper.UserMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective` |
| `mapper.UserRecoveryTokenMapper` | `countByExample`、`deleteByExample`、`deleteByPrimaryKey`、`insertSelective`、`selectByExample`、`selectByExampleWithRowbounds`、`selectByPrimaryKey`、`updateByExample`、`updateByExampleSelective`、`updateByPrimaryKey`、`updateByPrimaryKeySelective` |
| `mapper.custom.AccountRecoveryMapper` | `consumeToken`、`deleteExpiredTokens`、`findActiveAccount`、`findByAddress`、`findCurrentVersion`、`findLoginVersion`、`findValidToken`、`findValidTokenByDigest`、`insertToken`、`lockActiveAccount`、`lockToken`、`resetPassword`、`revokeUnsentToken` |
| `mapper.custom.CompositeHealthInfoMapper` | `selectAll`、`selectByPrimaryKey` |
| `mapper.custom.CompositeInquriyMapper` | `selectAll` |
| `mapper.custom.CompositeRootUserInfoMapper` | `selectBySeqRootLoginInfoId` |
| `mapper.custom.CompositeUserMapper` | `selectAll`、`selectAnalysisTarget`、`selectByPrimaryKey` |
| `mapper.custom.CustomJobMapper` | `count`、`selectByCreateTime`、`selectPageable` |
| `mapper.custom.RecoveryMailMapper` | `countAttempt`、`deleteExpiredPending`、`deleteExpiredSending`、`deleteExpiredThrottle`、`deleteRequest`、`enqueue`、`getAttempts`、`lockNextRequest`、`markSending`、`retry` |

- `HealthInfoFileSettingMapper.selectByPrimaryKey(HealthInfoFileSettingKey)` と `NewsInfoMapper.deleteByPrimaryKey(NewsInfoKey)` は ID を維持し、引数をそれぞれユーザ ID とお知らせ ID に変更。
- `mapper.custom.DataPurgeMapper.deleteExpired(String,LocalDateTime)` と内部型 `SqlProvider.deleteByUpdateDate(Map<String, String>)` を廃止。Tasklet が対象を選び、`UserMapper` と `ApiLogMapper` の `deleteExpired` を使う。
- [未使用 CRUD の調査](../1335/plan.md)、[用途別検索、回復処理、結合・集計、ジョブの統合先](../1338/plan.md)、[最終 SQL と呼び出し元](usage.tsv) を参照。旧 custom の 8 Mapper はすべて mapper 直下へ統合した。

### XML の付随定義

16 表の `Example_Where_Clause`、`Update_By_Example_Where_Clause`、`Base_Column_List` と回復系の `activeAccount`、`selectToken`、`newUnconsumedToken`を廃止。旧 [定義と参照箇所](../../../../ha-db/baseline-1345.md#sql-フラグメントの参照関係) の 51 定義・152 参照はともに 0 件。以下は旧 namespace で消えた resultMap と採番用 SQL。

| 旧ファイル | resultMap / selectKey |
| --- | --- |
| AccountRecoveryMapper.xml | `account`、`token` |
| CompositeHealthInfoMapper.xml | `BaseResultMap` |
| CompositeInquriyMapper.xml | `BaseResultMap` |
| CompositeRootUserInfoMapper.xml | `BaseResultMap` |
| CompositeUserMapper.xml | `BaseResultMap` |
| CustomJobMapper.xml | `BaseResultMap` |
| RecoveryMailMapper.xml | `mailRequest` |
| InquiryManagementMapper.xml | `BaseResultMap` |
| RootLoginInfoMapper.xml | `insert.selectKey` |
| RootUserRoleDetailMtMapper.xml | `BaseResultMap` |
| RootUserRoleMngMtMapper.xml | `BaseResultMap` |

## 単一主キーと結合結果

単一主キー 16 型の getter と setter は同じ型のまま対応する Entity に移した。旧 `entity.custom` 10 型のうち所有者確認用のキーは condition、残りは dto へ移した。既存の回復用 record 3 型には明示宣言がなかった。移行先の扱いは [型別の判断](../1340/plan.md) を参照。

| 旧型 | 移動・置換された旧宣言 |
| --- | --- |
| `entity.ApiLogKey` | `getSeqApiLogId()`、`setSeqApiLogId(Long)` |
| `entity.BmiRangeMtKey` | `getSeqBmiRangeMtId()`、`setSeqBmiRangeMtId(Long)` |
| `entity.HealthInfoFileSettingKey` | `getSeqUserId()`、`setSeqUserId(Long)` |
| `entity.HealthInfoKey` | `getSeqHealthInfoId()`、`setSeqHealthInfoId(Long)` |
| `entity.InquiryManagementKey` | `getSeqInquiryMngId()`、`setSeqInquiryMngId(Long)` |
| `entity.InquiryStatusMtKey` | `getInquiryStatus()`、`setInquiryStatus(String)` |
| `entity.InquiryTypeMtKey` | `getInquiryType()`、`setInquiryType(String)` |
| `entity.NewsInfoKey` | `getSeqNewsInfoId()`、`setSeqNewsInfoId(Long)` |
| `entity.RootLoginInfoKey` | `getSeqRootLoginInfoId()`、`setSeqRootLoginInfoId(Long)` |
| `entity.RootRoleMtKey` | `getSeqRootRoleMtId()`、`setSeqRootRoleMtId(Long)` |
| `entity.RootUserNoteInfoKey` | `getSeqRootUserNoteInfoId()`、`setSeqRootUserNoteInfoId(Long)` |
| `entity.RootUserRoleDetailMtKey` | `getSeqRootUserRoleDetailMtId()`、`setSeqRootUserRoleDetailMtId(Long)` |
| `entity.RootUserRoleMngMtKey` | `getSeqRootUserRoleMngMtId()`、`setSeqRootUserRoleMngMtId(Long)` |
| `entity.UserHealthGoalKey` | `getSeqHealthGoalId()`、`setSeqHealthGoalId(Long)` |
| `entity.UserKey` | `getSeqUserId()`、`setSeqUserId(Long)` |
| `entity.UserRecoveryTokenKey` | `getSeqUserRecoveryTokenId()`、`setSeqUserRecoveryTokenId(Long)` |
| `entity.custom.CompositeHealthInfo` | `getBmi()`、`getHealthInfoRegDate()`、`getHeight()`、`getOverWeightStatus()`、`getRangeMax()`、`getRangeMin()`、`getSeqBmiRangeMtId()`、`getStandardWeight()`、`getWeight()`、`setBmi(BigDecimal)`、`setHealthInfoRegDate(LocalDateTime)`、`setHeight(BigDecimal)`、`setOverWeightStatus(String)`、`setRangeMax(Integer)`、`setRangeMin(Integer)`、`setSeqBmiRangeMtId(Long)`、`setStandardWeight(BigDecimal)`、`setWeight(BigDecimal)` |
| `entity.custom.CompositeHealthInfoKey` | `getSeqHealthInfoId()`、`getSeqUserId()`、`setSeqHealthInfoId(Long)`、`setSeqUserId(Long)` |
| `entity.custom.CompositeInquiry` | `getInquiryStatus()`、`getInquiryStatusName()`、`getInquiryType()`、`getInquiryTypeName()`、`getRegDate()`、`getResponderLoginId()`、`getS3Key()`、`getSeqUserId()`、`getTitle()`、`getUpdateDate()`、`setInquiryStatus(String)`、`setInquiryStatusName(String)`、`setInquiryType(String)`、`setInquiryTypeName(String)`、`setRegDate(LocalDateTime)`、`setResponderLoginId(Long)`、`setS3Key(String)`、`setSeqUserId(Long)`、`setTitle(String)`、`setUpdateDate(LocalDateTime)` |
| `entity.custom.CompositeMonthlyRegData` | `getCount()`、`getDate()`、`setCount(Integer)`、`setDate(LocalDate)` |
| `entity.custom.CompositeRootUserInfo` | `getDeleteFlag()`、`getPassword()`、`getPasswordExpire()`、`getRegDate()`、`getRemarks()`、`getRole()`、`getRoleName()`、`getSeqRootUserRoleDetailMtId()`、`getSeqRootUserRoleMngMtId()`、`getUpdateDate()`、`setDeleteFlag(Boolean)`、`setPassword(String)`、`setPasswordExpire(LocalDate)`、`setRegDate(LocalDateTime)`、`setRemarks(String)`、`setRole(String)`、`setRoleName(String)`、`setSeqRootUserRoleDetailMtId(Long)`、`setSeqRootUserRoleMngMtId(Long)`、`setUpdateDate(LocalDateTime)` |
| `entity.custom.CompositeUser` | `getApiKey()`、`getBirthDate()`、`getGenderType()`、`getGoalWeight()`、`getMailAddress()`、`getPassword()`、`getPasswordExpire()`、`getRegDate()`、`getRemarks()`、`getUpdateDate()`、`isDeleteFlag()`、`isEnclosureCharFlag()`、`isFooterFlag()`、`isHeaderFlag()`、`isMaskFlag()`、`setApiKey(String)`、`setBirthDate(LocalDate)`、`setDeleteFlag(Boolean)`、`setEnclosureCharFlag(Boolean)`、`setFooterFlag(Boolean)`、`setGenderType(int)`、`setGoalWeight(BigDecimal)`、`setHeaderFlag(Boolean)`、`setMailAddress(String)`、`setMaskFlag(Boolean)`、`setPassword(String)`、`setPasswordExpire(LocalDate)`、`setRegDate(LocalDateTime)`、`setRemarks(String)`、`setUpdateDate(LocalDateTime)` |
| `entity.custom.CustomJobData` | `getEndTime()`、`getJobInstanceId()`、`getJobName()`、`getParameterName()`、`getParameterValue()`、`getStartTime()`、`getStatus()`、`setEndTime(LocalDateTime)`、`setJobInstanceId(long)`、`setJobName(String)`、`setParameterName(String)`、`setParameterValue(String)`、`setStartTime(LocalDateTime)`、`setStatus(String)` |
| `entity.custom.RecoveryAccount` | — |
| `entity.custom.RecoveryMailRequest` | — |
| `entity.custom.RecoveryToken` | — |

## Example と内部型

共通する宣言は一度だけ示す。各行の `X` は次表にある 16 個の Example の各名称で置換する。

| 旧型 | 共通の旧宣言 |
| --- | --- |
| `entity.BaseExample` | `getLimit()`、`getLock()`、`getPageable()`、`setLimit(Integer)`、`setLock(Boolean)`、`setPageable(Pageable)` |
| `entity.X` | `<init>()`、`clear()`、`createCriteria()`、`createCriteriaInternal()`、`getOrderByClause()`、`getOredCriteria()`、`isDistinct()`、`or()`、`or(Criteria)`、`setDistinct(boolean)`、`setOrderByClause(String)` |
| `entity.X.GeneratedCriteria` | `<init>()`、`addCriterion(String)`、`addCriterion(String,Object,Object,String)`、`addCriterion(String,Object,String)`、`getAllCriteria()`、`getCriteria()`、`isValid()` |
| `entity.X.Criteria` | `<init>()` |
| `entity.X.Criterion` | `<init>(String)`、`<init>(String,Object)`、`<init>(String,Object,Object)`、`<init>(String,Object,Object,String)`、`<init>(String,Object,String)`、`getCondition()`、`getSecondValue()`、`getTypeHandler()`、`getValue()`、`isBetweenValue()`、`isListValue()`、`isNoValue()`、`isSingleValue()` |

各 `GeneratedCriteria` の列別メソッド名は `and` ＋ 下表の列名 ＋ 次の接尾辞。型 T ごとに全組み合わせを照合した。

- 引数なしは `IsNull`、`IsNotNull`。
- 引数 T は `EqualTo`、`NotEqualTo`、`GreaterThan`、`GreaterThanOrEqualTo`、`LessThan`、`LessThanOrEqualTo`。String に限り `Like`、`NotLike` も含む。
- 引数 `List<T>` は `In`、`NotIn`。引数 T, T は `Between`、`NotBetween`。

| X | T と列名 | 列別メソッド数 |
| --- | --- | ---: |
| ApiLogExample | Boolean — `DeleteFlag`<br>Integer — `HttpStatus`<br>LocalDateTime — `RegDate`、`RequestDate`、`ResponseDate`、`UpdateDate`<br>Long — `SeqApiLogId`<br>String — `ApiName`、`Body`、`Detail`、`HttpMethod`、`TransactionId`、`Url` | 168 |
| BmiRangeMtExample | Boolean — `DeleteFlag`<br>Integer — `RangeMax`、`RangeMin`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqBmiRangeMtId`<br>String — `OverWeightStatus` | 86 |
| HealthInfoExample | BigDecimal — `Bmi`、`Height`、`StandardWeight`、`Weight`<br>Boolean — `DeleteFlag`<br>LocalDateTime — `HealthInfoRegDate`、`RegDate`、`UpdateDate`<br>Long — `SeqBmiRangeMtId`、`SeqHealthInfoId`、`SeqUserId` | 132 |
| HealthInfoFileSettingExample | Boolean — `EnclosureCharFlag`、`FooterFlag`、`HeaderFlag`、`MaskFlag`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqUserId` | 84 |
| InquiryManagementExample | Boolean — `DeleteFlag`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `ResponderLoginId`、`SeqInquiryMngId`、`SeqUserId`<br>String — `InquiryStatus`、`InquiryType`、`S3Key`、`Title` | 128 |
| InquiryStatusMtExample | Boolean — `DeleteFlag`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>String — `InquiryStatus`、`Name` | 64 |
| InquiryTypeMtExample | Boolean — `DeleteFlag`、`DispFlag`<br>Integer — `DispOrder`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>String — `Description`、`InquiryType`、`Name` | 102 |
| NewsInfoExample | Boolean — `DeleteFlag`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqNewsInfoId`<br>String — `S3Key` | 62 |
| RootLoginInfoExample | Boolean — `DeleteFlag`<br>LocalDate — `PasswordExpire`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqRootLoginInfoId`、`SeqRootUserRoleMngMtId`<br>String — `Password`、`Remarks` | 100 |
| RootRoleMtExample | Boolean — `DeleteFlag`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqRootRoleMtId`<br>String — `Role`、`RoleName` | 76 |
| RootUserNoteInfoExample | Boolean — `DeleteFlag`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqRootLoginInfoId`、`SeqRootUserNoteInfoId`<br>String — `S3Key`、`Title` | 88 |
| RootUserRoleDetailMtExample | LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqRootRoleMtId`、`SeqRootUserRoleDetailMtId`、`SeqRootUserRoleMngMtId` | 60 |
| RootUserRoleMngMtExample | LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqRootUserRoleMngMtId` | 36 |
| UserExample | Boolean — `DeleteFlag`<br>Integer — `GenderType`<br>LocalDate — `BirthDate`、`PasswordExpire`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqUserId`<br>String — `ApiKey`、`MailAddress`、`Password`、`Remarks` | 140 |
| UserHealthGoalExample | BigDecimal — `Weight`<br>Boolean — `DeleteFlag`<br>LocalDateTime — `RegDate`、`UpdateDate`<br>Long — `SeqHealthGoalId`、`SeqUserId` | 72 |
| UserRecoveryTokenExample | Boolean — `DeleteFlag`<br>LocalDateTime — `RegDate`、`TokenCreateDate`、`UpdateDate`<br>Long — `SeqUserId`、`SeqUserRecoveryTokenId`<br>String — `Token` | 86 |
