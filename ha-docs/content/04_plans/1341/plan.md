# 主キーと採番値の利用調査（Issue #1341）

[Flyway](../../../../ha-db/src/main/resources/db/migration/) の V1.0.0～V1.0.5 と [Mapper XML](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/) 19件を照合した。V1.0.1 で API_LOG が追加され、V1.0.2 で旧 API_COMMUNICATION_DATA が削除された。V1.0.4 で回復メールと試行回数のテーブルが追加された。

## 業務テーブル18件

次の14件は BIGINT の AUTO_INCREMENT。Mapper 名は末尾の Mapper を省略した。登録後に ID を使う6件だけ、単一 Entity の insert で JDBC 生成キーを取得する。

| テーブル | 主キー | Mapper | 書き戻し先と用途 |
| --- | --- | --- | --- |
| USER | SEQ_USER_ID | User | seqUserId をファイル設定・健康目標の登録に使用 |
| HEALTH_INFO | SEQ_HEALTH_INFO_ID | HealthInfo | seqHealthInfoId を健康情報登録結果に転記 |
| ROOT_USER_ROLE_MNG_MT | SEQ_ROOT_USER_ROLE_MNG_MT_ID | RootUserRoleMngMt | seqRootUserRoleMngMtId を権限明細とログイン情報に設定 |
| ROOT_LOGIN_INFO | SEQ_ROOT_LOGIN_INFO_ID | RootLoginInfo | seqRootLoginInfoId を管理者登録の応答に設定 |
| NEWS_INFO | SEQ_NEWS_INFO_ID | NewsInfo | seqNewsInfoId を S3 に保存する本文 JSON に設定 |
| ROOT_USER_NOTE_INFO | SEQ_ROOT_USER_NOTE_INFO_ID | RootUserNoteInfo | seqRootUserNoteInfoId を Slack 通知に使用 |
| API_LOG | SEQ_API_LOG_ID | ApiLog | insert 後の ID 参照なし |
| INQUIRY_MANAGEMENT | SEQ_INQUIRY_MNG_ID | InquiryManagement | insert 後の ID 参照なし |
| ROOT_USER_ROLE_DETAIL_MT | SEQ_ROOT_USER_ROLE_DETAIL_MT_ID | RootUserRoleDetailMt | insert 後の ID 参照なし |
| USER_HEALTH_GOAL | SEQ_HEALTH_GOAL_ID | UserHealthGoal | insert 後の ID 参照なし |
| USER_RECOVERY_TOKEN | SEQ_USER_RECOVERY_TOKEN_ID | UserRecoveryToken | insert、insertToken 後の ID 参照なし |
| USER_RECOVERY_MAIL_REQUEST | REQUEST_ID | UserRecoveryMailRequest | enqueue 後の ID 参照なし。送信側で対象を検索 |
| BMI_RANGE_MT | SEQ_BMI_RANGE_MT_ID | BmiRangeMt | 参照のみ |
| ROOT_ROLE_MT | SEQ_ROOT_ROLE_MT_ID | RootRoleMt | 参照のみ |

次の4件は AUTO_INCREMENT を使用しない。

| テーブル | 主キー | Mapper | 扱い |
| --- | --- | --- | --- |
| HEALTH_INFO_FILE_SETTING | SEQ_USER_ID（BIGINT） | HealthInfoFileSetting | insert に登録済みの利用者 ID を渡す |
| INQUIRY_STATUS_MT | INQUIRY_STATUS（VARCHAR(2)） | InquiryStatusMt | 参照のみ |
| INQUIRY_TYPE_MT | INQUIRY_TYPE（VARCHAR(2)） | InquiryTypeMt | 参照のみ |
| USER_RECOVERY_THROTTLE | ACTION_NAME、KEY_DIGEST、WINDOW_START | UserRecoveryThrottle | countAttempt の複合キーを呼び出し側で指定。重複時は回数を更新 |

## Spring Batch の管理テーブル9件

BatchJobExecutionMapper は実行履歴を参照する。登録と採番は Spring Batch が管理し、AUTO_INCREMENT を使わない。V1.0.3 は BATCH_JOB_SEQ を BATCH_JOB_INSTANCE_SEQ に改名している。

| テーブル | 主キー | 採番方式 |
| --- | --- | --- |
| BATCH_JOB_INSTANCE | JOB_INSTANCE_ID | BATCH_JOB_INSTANCE_SEQ |
| BATCH_JOB_EXECUTION | JOB_EXECUTION_ID | BATCH_JOB_EXECUTION_SEQ |
| BATCH_STEP_EXECUTION | STEP_EXECUTION_ID | BATCH_STEP_EXECUTION_SEQ |
| BATCH_JOB_EXECUTION_CONTEXT | JOB_EXECUTION_ID | 親の実行 ID |
| BATCH_STEP_EXECUTION_CONTEXT | STEP_EXECUTION_ID | 親の実行 ID |
| BATCH_JOB_EXECUTION_PARAMS | なし | 実行 ID に紐づくパラメータ |
| BATCH_JOB_INSTANCE_SEQ、BATCH_JOB_EXECUTION_SEQ、BATCH_STEP_EXECUTION_SEQ | なし | 各テーブルの ID 列で採番値を管理 |

## 取得方式の決定

- 登録 SQL 15件のうち insert が12件、残りは insertToken、enqueue、countAttempt。insertSelective は [#1335](../1335/plan.md) で削除済み。複数行の一括 INSERT や MyBatis のバッチ実行はない。API ログ取込バッチは ApiLogSqsImportTasklet から1件ずつ登録する。管理者の権限明細も同じ権限管理 ID を使って1件ずつ登録する。
- [MyBatis の生成キー取得](https://mybatis.org/mybatis-3/sqlmap-xml.html) に従い、useGeneratedKeys と keyProperty の組を4件から6件へ変更した。単一列のキーを扱い、keyColumn と SELECT LAST_INSERT_ID() は変更前後とも0件。
- RootLoginInfo では selectKey が JDBC の設定に優先していた。selectKey と SELECT @@IDENTITY を各1件から0件へ削減した。INSERT の列、バインド値、戻り値の登録件数は維持する。
- NewsInfo と RootUserNoteInfo は後続処理が登録後の ID を参照していたが、Mapper に書き戻し指定がなかった。生成キーを受け取って各処理へ渡す。既存の S3 本文や過去の通知は変更しない。
