# 主キーと利用箇所の一覧

[Flyway](../../../../ha-db/src/main/resources/db/migration/) の作成・変更・削除を反映した27表を確認した。旧 API_COMMUNICATION_DATA は廃止済み。以下の16表では [Entity](../../../../ha-db/src/main/java/jp/co/ha/db/entity/) に主キーを移し、同名の Key を廃止する。問い合わせの区分2列は String、ほかは Long。従来の採番方式は変えない。

| テーブル | 主キー列 | プロパティ |
| --- | --- | --- |
| API_LOG | SEQ_API_LOG_ID | seqApiLogId |
| BMI_RANGE_MT | SEQ_BMI_RANGE_MT_ID | seqBmiRangeMtId |
| HEALTH_INFO | SEQ_HEALTH_INFO_ID | seqHealthInfoId |
| HEALTH_INFO_FILE_SETTING | SEQ_USER_ID | seqUserId |
| INQUIRY_MANAGEMENT | SEQ_INQUIRY_MNG_ID | seqInquiryMngId |
| INQUIRY_STATUS_MT | INQUIRY_STATUS | inquiryStatus |
| INQUIRY_TYPE_MT | INQUIRY_TYPE | inquiryType |
| NEWS_INFO | SEQ_NEWS_INFO_ID | seqNewsInfoId |
| ROOT_LOGIN_INFO | SEQ_ROOT_LOGIN_INFO_ID | seqRootLoginInfoId |
| ROOT_ROLE_MT | SEQ_ROOT_ROLE_MT_ID | seqRootRoleMtId |
| ROOT_USER_NOTE_INFO | SEQ_ROOT_USER_NOTE_INFO_ID | seqRootUserNoteInfoId |
| ROOT_USER_ROLE_DETAIL_MT | SEQ_ROOT_USER_ROLE_DETAIL_MT_ID | seqRootUserRoleDetailMtId |
| ROOT_USER_ROLE_MNG_MT | SEQ_ROOT_USER_ROLE_MNG_MT_ID | seqRootUserRoleMngMtId |
| USER | SEQ_USER_ID | seqUserId |
| USER_HEALTH_GOAL | SEQ_HEALTH_GOAL_ID | seqHealthGoalId |
| USER_RECOVERY_TOKEN | SEQ_USER_RECOVERY_TOKEN_ID | seqUserRecoveryTokenId |

## 残る11表

- 回復処理の USER_RECOVERY_MAIL_REQUEST は REQUEST_ID、USER_RECOVERY_THROTTLE は ACTION_NAME・KEY_DIGEST・WINDOW_START の複合主キー。いずれも廃止対象の型を使わない。
- Spring Batch の BATCH_JOB_INSTANCE、BATCH_JOB_EXECUTION、BATCH_STEP_EXECUTION はそれぞれ JOB_INSTANCE_ID、JOB_EXECUTION_ID、STEP_EXECUTION_ID が主キー。BATCH_JOB_EXECUTION_CONTEXT と BATCH_STEP_EXECUTION_CONTEXT は各実行 ID が主キー。BATCH_JOB_EXECUTION_PARAMS と採番表 BATCH_JOB_SEQ、BATCH_JOB_EXECUTION_SEQ、BATCH_STEP_EXECUTION_SEQ は主キー定義なし。いずれも Batch 管理表のため変更しない。

## 呼び出しと互換性

[業務サービス](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/) から [Mapper](../../../../ha-db/src/main/java/jp/co/ha/db/mapper/) に渡す引数を変更する。HealthInfoFileSettingMapper と CompositeUserMapper の selectByPrimaryKey は seqUserId、NewsInfoMapper の deleteByPrimaryKey は seqNewsInfoId を `@Param` で指定する。更新は従来どおり行を渡す。XML の旧 parameterType を外し、既存のバインド名と resultMap を維持する。

CompositeUser、CompositeRootUserInfo、CompositeInquiry はそれぞれ seqUserId、seqRootLoginInfoId、seqInquiryMngId と Serializable を直接持つ。[CompositeHealthInfoKey](../../../../ha-db/src/main/java/jp/co/ha/db/entity/custom/CompositeHealthInfoKey.java) は健康情報 ID と所有者 ID を一緒に渡すため維持する。[詳細検索](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/custom/CompositeHealthInfoMapper.xml) で両 ID と未削除条件を照合する。

変更した19型は直列化可能で、serialVersionUID を維持する。フィールドの宣言元が変わるため旧版の直列化データからの ID 復元は保証しない。[マスタキャッシュ](../../../../ha-business/src/main/java/jp/co/ha/business/cache/) はプロセス内の Caffeine に BMI 範囲と権限の一覧を保持し、再起動後に再取得する。調査したアプリに旧 Entity の直列化データを永続化・再読込する経路は見当たらない。切り戻し時は Entity と Mapper、XML、業務サービスをまとめて戻す。
