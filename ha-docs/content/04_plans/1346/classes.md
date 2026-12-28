# クラスとパッケージの対応表

[比較結果](results.md) の補足。基準コミットからパスが変わった本体 138 ファイルとテスト関連 23 ファイルを対象にした。クラス名はトップレベルの型を示し、インターフェース、アノテーション、テスト補助型も含む。パッケージの共通接頭辞 `jp.co.ha.` は省略した。

## レビュー後の対応

下記は `2a2de195c` 以降の変更。各アプリの `controller.XXXController` に対し、同じ機能に `service.XXXService` と `service.impl.XXXServiceImpl` を置く。`ApiController` に対応する契約は `ApiService` となる。業務層への委譲先は [DI 設計](../../03_design/00_共通仕様/Springの依存性注入.md) を参照する。

| 対象 | 変更内容 |
| --- | --- |
| ha-api | 健康情報の登録と照会を `HealthInfoRegistApiService` と `HealthInfoReferenceApiService` に改名した。 |
| ha-dashboard | `UserFormService` を `UserRegistService` と `UserSettingService` に分けた。`HealthHistoryViewService` の表示処理を登録・照会の各 Service に移し、業務側の `HealthHistoryService` を共有する。詳細画面は `HealthInfoRefDetailController` に綴りを修正した。 |
| ha-root | お知らせとメモは一覧・登録・編集・削除に、問い合わせは一覧・編集・通知に、マスタは権限・問い合わせステータスの一覧に分けた。各 Service は対応する操作の Controller 名に合わせた。 |

以下の各表は初回移行時点の記録。

## 統合した CRUD

各行で契約と実装の両方を統合した。旧型を参照する互換用クラスは残していない。Mapper の SQL とメソッド単位の AOP、トランザクション指定を維持した。

| 旧契約 | 統合後の契約 |
| --- | --- |
| `HealthInfoFileSettingCreateService`、`HealthInfoFileSettingUpdateService` | [HealthInfoFileSettingWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/HealthInfoFileSettingWriteService.java) |
| `HealthInfoCreateService`、`HealthInfoUpdateService` | [HealthInfoWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/HealthInfoWriteService.java) |
| `InquiryManagementCreateService`、`InquiryManagementUpdateService` | [InquiryManagementWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/InquiryManagementWriteService.java) |
| `NewsInfoCreateService`、`NewsInfoDeleteService`、`NewsInfoUpdateService` | [NewsInfoWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/NewsInfoWriteService.java) |
| `RootLoginInfoCreateService`、`RootLoginInfoUpdateService` | [RootLoginInfoWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/RootLoginInfoWriteService.java) |
| `RootUserNoteInfoCreateService`、`RootUserNoteInfoUpdateService` | [RootUserNoteInfoWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/RootUserNoteInfoWriteService.java) |
| `RootUserRoleDetailMtCreateService`、`RootUserRoleDetailMtDeleteService` | [RootUserRoleDetailMtWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/RootUserRoleDetailMtWriteService.java) |
| `UserHealthGoalCreateService`、`UserHealthGoalUpdateService` | [UserHealthGoalWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/UserHealthGoalWriteService.java) |
| `UserRecoveryTokenCreateService`、`UserRecoveryTokenSearchService` | `UserRecoveryTokenService` に統合した後、[#1390](https://github.com/kohei-okazaki/work-3g/issues/1390) で旧方式のサービスを削除した。 |
| `UserCreateService`、`UserUpdateService` | [DashboardUserInfoWriteService](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/DashboardUserInfoWriteService.java) |

## 移動・改名した型

左側のパッケージから右側へ移動した。型名も変わった場合だけ新しい名前を併記した。複数の旧型が同じ型になった行は上記の統合に含む。

`BaseAppApiController` と `BaseAppApiService`、共通 Controller のテストは、当初 `api.healthinfo` 配下に移した。この3クラスについては [#1411](https://github.com/kohei-okazaki/work-3g/issues/1411) で共通化した後の配置を示す。

| 区分 | 変更前 | 変更後 | 型名 |
| --- | --- | --- | --- |
| 本体 | `business.api.healthinfoapp.controller` | `api.common` | `BaseAppApiController` |
| 本体 | `business.api.healthinfoapp.service` | `api.common` | `BaseAppApiService` |
| 本体 | `business.api.healthinfoapp.service` | `api.healthinfo.service` | `HealthInfoReferenceService`、`HealthInfoRegistService` |
| 本体 | `business.api.healthinfoapp.service` | `business.healthinfo.service.impl` | `CommonService → HealthApiAccessServiceImpl` |
| 本体 | `business.api.healthinfoapp.service.impl` | `api.healthinfo.service.impl` | `HealthInfoReferenceServiceImpl`、`HealthInfoRegistServiceImpl` |
| 本体 | `business.component` | `business.breathingcapacity.service.impl` | `BreathingCapacityApiComponent → BreathingCapacityCalculationServiceImpl` |
| 本体 | `business.component` | `business.calorie.service.impl` | `CalorieApiComponent → CalorieCalculationServiceImpl` |
| 本体 | `business.component` | `business.inquiry.service.impl` | `InquiryComponent → InquiryManagementServiceImpl` |
| 本体 | `business.component` | `business.news.service.impl` | `NewsComponent → NewsPublicationServiceImpl` |
| 本体 | `business.component` | `business.user.service.impl` | `UserComponent → UserAccountServiceImpl` |
| 本体 | `business.component` | `dashboard.login.auth` | `DashboardAuthInterceptor` |
| 本体 | `business.component.annotation` | `dashboard.security` | `MultiSubmitToken`、`NonAuth` |
| 本体 | `business.db.crud.create` | `business.db.crud` | `AccountRecoveryCreateService`、`ApiLogCreateService`、`HealthInfoCreateService → HealthInfoWriteService`、`HealthInfoFileSettingCreateService → HealthInfoFileSettingWriteService`、`InquiryManagementCreateService → InquiryManagementWriteService` |
| 本体 | `business.db.crud.create` | `business.db.crud` | `NewsInfoCreateService → NewsInfoWriteService`、`RootLoginInfoCreateService → RootLoginInfoWriteService`、`RootUserNoteInfoCreateService → RootUserNoteInfoWriteService`、`RootUserRoleDetailMtCreateService → RootUserRoleDetailMtWriteService`、`RootUserRoleMngMtCreateService` |
| 本体 | `business.db.crud.create` | `business.db.crud` | `UserCreateService → UserWriteService`、`UserHealthGoalCreateService → UserHealthGoalWriteService`、`UserRecoveryTokenCreateService → UserRecoveryTokenService` |
| 本体 | `business.db.crud.create.impl` | `business.db.crud.impl` | `AccountRecoveryCreateServiceImpl`、`ApiLogCreateServiceImpl`、`HealthInfoCreateServiceImpl → HealthInfoWriteServiceImpl`、`HealthInfoFileSettingCreateServiceImpl → HealthInfoFileSettingWriteServiceImpl`、`InquiryManagementCreateServiceImpl → InquiryManagementWriteServiceImpl` |
| 本体 | `business.db.crud.create.impl` | `business.db.crud.impl` | `NewsInfoCreateServiceImpl → NewsInfoWriteServiceImpl`、`RootLoginInfoCreateServiceImpl → RootLoginInfoWriteServiceImpl`、`RootUserNoteInfoCreateServiceImpl → RootUserNoteInfoWriteServiceImpl`、`RootUserRoleDetailMtCreateServiceImpl → RootUserRoleDetailMtWriteServiceImpl`、`RootUserRoleMngMtCreateServiceImpl` |
| 本体 | `business.db.crud.create.impl` | `business.db.crud.impl` | `UserCreateServiceImpl → UserWriteServiceImpl`、`UserHealthGoalCreateServiceImpl → UserHealthGoalWriteServiceImpl`、`UserRecoveryTokenCreateServiceImpl → UserRecoveryTokenServiceImpl` |
| 本体 | `business.db.crud.delete` | `business.db.crud` | `AccountRecoveryDeleteService`、`NewsInfoDeleteService → NewsInfoWriteService`、`RootUserRoleDetailMtDeleteService → RootUserRoleDetailMtWriteService` |
| 本体 | `business.db.crud.delete.impl` | `business.db.crud.impl` | `AccountRecoveryDeleteServiceImpl`、`NewsInfoDeleteServiceImpl → NewsInfoWriteServiceImpl`、`RootUserRoleDetailMtDeleteServiceImpl → RootUserRoleDetailMtWriteServiceImpl` |
| 本体 | `business.db.crud.read` | `business.api.service` | `ApiLogSearchService` |
| 本体 | `business.db.crud.read` | `business.db.crud` | `AccountRecoverySearchService`、`BmiRangeMtSearchService`、`HealthInfoFileSettingSearchService`、`HealthInfoSearchService`、`InquiryManagementSelectService` |
| 本体 | `business.db.crud.read` | `business.db.crud` | `InquiryTypeMtSearchService`、`NewsInfoSearchService`、`RootLoginInfoSearchService`、`RootRoleMtSearchService`、`RootUserNoteInfoSearchService` |
| 本体 | `business.db.crud.read` | `business.db.crud` | `UserHealthGoalSelectService`、`UserRecoveryTokenSearchService → UserRecoveryTokenService`、`UserSearchService` |
| 本体 | `business.db.crud.read` | `business.job.service` | `BatchJobSearchService` |
| 本体 | `business.db.crud.read` | `business.tools.service` | `InquiryStatusMtSearchService` |
| 本体 | `business.db.crud.read.impl` | `business.api.service.impl` | `ApiLogSearchServiceImpl` |
| 本体 | `business.db.crud.read.impl` | `business.db.crud.impl` | `AccountRecoverySearchServiceImpl`、`BmiRangeMtSearchServiceImpl`、`HealthInfoFileSettingSearchServiceImpl`、`HealthInfoSearchServiceImpl`、`InquiryManagementSelectServiceImpl` |
| 本体 | `business.db.crud.read.impl` | `business.db.crud.impl` | `InquiryTypeMtSearchServiceImpl`、`NewsInfoSearchServiceImpl`、`RootLoginInfoSearchServiceImpl`、`RootRoleMtSearchServiceImpl`、`RootUserNoteInfoSearchServiceImpl` |
| 本体 | `business.db.crud.read.impl` | `business.db.crud.impl` | `UserHealthGoalSelectServiceImpl`、`UserRecoveryTokenSearchServiceImpl → UserRecoveryTokenServiceImpl`、`UserSearchServiceImpl` |
| 本体 | `business.db.crud.read.impl` | `business.job.service.impl` | `BatchJobSearchServiceImpl` |
| 本体 | `business.db.crud.read.impl` | `business.tools.service.impl` | `InquiryStatusMtSearchServiceImpl` |
| 本体 | `business.db.crud.update` | `business.db.crud` | `AccountRecoveryUpdateService`、`HealthInfoFileSettingUpdateService → HealthInfoFileSettingWriteService`、`HealthInfoUpdateService → HealthInfoWriteService`、`InquiryManagementUpdateService → InquiryManagementWriteService`、`NewsInfoUpdateService → NewsInfoWriteService` |
| 本体 | `business.db.crud.update` | `business.db.crud` | `RootLoginInfoUpdateService → RootLoginInfoWriteService`、`RootUserNoteInfoUpdateService → RootUserNoteInfoWriteService`、`UserHealthGoalUpdateService → UserHealthGoalWriteService`、`UserUpdateService → UserWriteService` |
| 本体 | `business.db.crud.update.impl` | `business.db.crud.impl` | `AccountRecoveryUpdateServiceImpl`、`HealthInfoFileSettingUpdateServiceImpl → HealthInfoFileSettingWriteServiceImpl`、`HealthInfoUpdateServiceImpl → HealthInfoWriteServiceImpl`、`InquiryManagementUpdateServiceImpl → InquiryManagementWriteServiceImpl`、`NewsInfoUpdateServiceImpl → NewsInfoWriteServiceImpl` |
| 本体 | `business.db.crud.update.impl` | `business.db.crud.impl` | `RootLoginInfoUpdateServiceImpl → RootLoginInfoWriteServiceImpl`、`RootUserNoteInfoUpdateServiceImpl → RootUserNoteInfoWriteServiceImpl`、`UserHealthGoalUpdateServiceImpl → UserHealthGoalWriteServiceImpl`、`UserUpdateServiceImpl → UserWriteServiceImpl` |
| 本体 | `business.dto` | `business.breathingcapacity.dto` | `BreathingCapacityParam`、`BreathingCapacityResult` |
| 本体 | `business.dto` | `business.calorie.dto` | `CalorieCalcParam`、`CalorieCalcResult` |
| 本体 | `business.dto` | `business.healthinfo.dto` | `HealthInfoDto`、`HealthInfoRefDetailDto` |
| 本体 | `business.dto` | `business.inquiry.dto` | `InquiryDto` |
| 本体 | `business.dto` | `business.news.dto` | `NewsDto` |
| 本体 | `business.dto` | `business.user.dto` | `UserDto` |
| 本体 | `business.healthInfo` | `dashboard.healthinfo.dto` | `HealthInfoGraphModel` |
| 本体 | `business.healthInfo.service` | `business.healthinfo.service` | `HealthInfoCalcService` |
| 本体 | `business.healthInfo.service` | `dashboard.healthinfo.service` | `HealthInfoGraphService` |
| 本体 | `business.healthInfo.service.annotation` | `dashboard.healthinfo.service.annotation` | `HealthInfoDownloadCsv`、`HealthInfoDownloadExcel`、`HealthInfoUploadCsv`、`ReferenceDownloadCsv`、`ReferenceDownloadExcel` |
| 本体 | `business.healthInfo.service.impl` | `business.healthinfo.service.impl` | `HealthInfoCalcServiceImpl` |
| 本体 | `business.healthInfo.service.impl` | `dashboard.healthinfo.service.impl` | `HealthInfoCsvDownloadServiceImpl`、`HealthInfoCsvUploadServiceImpl`、`HealthInfoExcelDownloadServiceImpl`、`HealthInfoGraphServiceImpl`、`HealthInfoReferCsvDownloadServiceImpl` |
| 本体 | `business.healthInfo.service.impl` | `dashboard.healthinfo.service.impl` | `HealthInfoReferExcelDownloadServiceImpl` |
| 本体 | `business.healthInfo.type` | `business.healthinfo.type` | `HealthInfoStatus` |
| 本体 | `business.healthInfo.type` | `business.type` | `GenderType` |
| 本体 | `business.io.file.csv.model` | `dashboard.healthinfo.dto` | `HealthInfoCsvDownloadModel`、`HealthInfoCsvUploadModel` |
| 本体 | `business.recovery` | `business.recovery.service` | `AccountRecoveryService`、`RecoveryMailQueueService` |
| 本体 | `business.recovery.impl` | `business.recovery.service.impl` | `AccountRecoveryServiceImpl`、`RecoveryMailQueueServiceImpl` |
| 本体 | `dashboard.login.auth` | `dashboard.security` | `DashboardAuthInfo` |
| 本体 | `root.config` | `root.contents.auth.service.impl` | `AuthServiceImpl` |
| 本体 | `root.contents.api.service` | `root.contents.api.service.impl` | `ApiLogServiceImpl` |
| 本体 | `root.contents.appuser.service` | `root.contents.appuser.service.impl` | `AppUserServiceImpl` |
| 本体 | `root.contents.healthinfo.service` | `root.contents.healthinfo.service.impl` | `HealthInfoServiceImpl` |
| 本体 | `root.contents.inquiry.service` | `root.contents.inquiry.service.impl` | `InquiryServiceImpl` |
| 本体 | `root.contents.job.service` | `root.contents.job.service.impl` | `JobServiceImpl` |
| 本体 | `root.contents.news.service` | `root.contents.news.service.impl` | `NewsServiceImpl` |
| 本体 | `root.type` | `business.user.type` | `RootRoleType` |
| テスト | `business.api.healthinfoapp.controller` | `api.common` | `BaseAppApiControllerTest` |
| テスト | `business.api.healthinfoapp.service` | `api.healthinfo.service.impl` | `CommonServiceTest` |
| テスト | `business.api.healthinfoapp.service.impl` | `api.healthinfo.service.impl` | `HealthInfoAppServicesTest` |
| テスト | `business.component` | `business.inquiry.service.impl` | `InquiryComponentTest → InquiryManagementServiceImplTest` |
| テスト | `business.component` | `business.news.service.impl` | `NewsComponentTest → NewsPublicationServiceImplTest` |
| テスト | `business.component` | `business.user.service.impl` | `UserComponentTest → UserAccountServiceImplTest` |
| テスト | `business.component` | `dashboard.login.auth` | `DashboardAuthInterceptorTest` |
| テスト | `business.db.crud.create.impl` | `business.db.crud.impl` | `CreateServicesTest` |
| テスト | `business.db.crud.delete.impl` | `business.db.crud.impl` | `DeleteServicesTest` |
| テスト | `business.db.crud.read.impl` | `business.db.crud.impl` | `ActiveRecordSearchServiceTest`、`AdditionalSearchServicesTest`、`HealthInfoSearchServiceImplTest`、`MapperSql`、`UserSearchServiceImplTest` |
| テスト | `business.db.crud.update.impl` | `business.db.crud.impl` | `UpdateServicesTest` |
| テスト | `business.dto` | `business.healthinfo.dto` | `HealthInfoDtoTest` |
| テスト | `business.healthinfo` | `business.healthinfo.service.impl` | `HealthInfoCalcServiceTest` |
| テスト | `business.healthinfo` | `dashboard.healthinfo.service.impl` | `HealthInfoFileServicesTest`、`HealthInfoGraphServiceTest` |
| テスト | `business.recovery.impl` | `business.recovery.service.impl` | `AccountRecoveryServiceTest`、`RecoveryAuthorizationTest`、`RecoveryMailQueueServiceTest` |
| テスト | `root.config` | `root.contents.auth.service.impl` | `AuthServiceImplTest` |

## 廃止した実装

- 旧 CRUD の操作別契約と実装は統合表のとおり廃止した。21 組を 10 組に統合し、差し引き 11 契約と 11 実装を削減した。
- 抽象基底 `CommonService` の継承を廃止し、利用判定を `HealthApiAccessService` で提供する。登録と照会でそれぞれ注入する。
- `UserComponent`、`NewsComponent`、`InquiryComponent`、`CalorieApiComponent`、`BreathingCapacityApiComponent` は機能用 Service に置き換えた。従来の呼び出し口を残さず、同一処理の二重登録を防いだ。
- 入れ子の `AccountRecoveryService.ConfirmedPassword` は専用の DTO に移した。文字列表現に秘密情報を出さない。
- API、画面、ジョブ、Mapper の操作自体を廃止したものはない。

## 新設した型

旧型の移動先に当たらないものを示す。クラス分割に伴う新しい Service 契約とテストも含む。

| 区分 | パッケージ | 型名 |
| --- | --- | --- |
| 本体 | `business.appuser.service` | `AdminAccountQueryService`、`AppUserMaintenanceService` |
| 本体 | `business.appuser.service.impl` | `AdminAccountQueryServiceImpl`、`AppUserMaintenanceServiceImpl` |
| 本体 | `business.breathingcapacity.service` | `BreathingCapacityCalculationService` |
| 本体 | `business.calorie.service` | `CalorieCalculationService` |
| 本体 | `business.healthinfo.calculator` | `HealthMeasurementCalculator` |
| 本体 | `business.healthinfo.service` | `AdminHealthQueryService`、`HealthApiAccessService`、`HealthHistoryService`、`HealthRecordService`、`HealthRegistrationService`、`HealthRevisionService`、`HealthSubmissionService` |
| 本体 | `business.healthinfo.service.impl` | `AdminHealthQueryServiceImpl`、`HealthHistoryServiceImpl`、`HealthRecordServiceImpl`、`HealthRegistrationServiceImpl`、`HealthRevisionServiceImpl`、`HealthSubmissionServiceImpl` |
| 本体 | `business.healthinfo.validator` | `HealthSubmissionValidator` |
| 本体 | `business.inquiry.service` | `InquiryManagementService`、`InquiryWorkflowService` |
| 本体 | `business.inquiry.service.impl` | `InquiryWorkflowServiceImpl` |
| 本体 | `business.login.service` | `LoginOverviewService`、`LoginVersionService` |
| 本体 | `business.login.service.impl` | `LoginOverviewServiceImpl`、`LoginVersionServiceImpl` |
| 本体 | `business.news.service` | `NewsMaintenanceService`、`NewsPublicationService` |
| 本体 | `business.news.service.impl` | `NewsMaintenanceServiceImpl` |
| 本体 | `business.note.service` | `NoteManagementService` |
| 本体 | `business.note.service.impl` | `NoteManagementServiceImpl` |
| 本体 | `business.recovery.dto` | `ConfirmedPassword` |
| 本体 | `business.tools.service` | `RoleCatalogService` |
| 本体 | `business.tools.service.impl` | `RoleCatalogServiceImpl` |
| 本体 | `business.top.service` | `RegistrationSummaryService` |
| 本体 | `business.top.service.impl` | `RegistrationSummaryServiceImpl` |
| 本体 | `business.user.exception` | `InvalidAdministratorInput` |
| 本体 | `business.user.service` | `AdministratorQueryService`、`AdministratorRegistrationService`、`AdministratorUpdateService`、`UserAccountService` |
| 本体 | `business.user.service.impl` | `AdministratorQueryServiceImpl`、`AdministratorRegistrationServiceImpl`、`AdministratorUpdateServiceImpl` |
| 本体 | `dashboard.breathingcapacity.service` | `BreathingCapacityFormService` |
| 本体 | `dashboard.breathingcapacity.service.impl` | `BreathingCapacityFormServiceImpl` |
| 本体 | `dashboard.calorie.service` | `CalorieFormService` |
| 本体 | `dashboard.calorie.service.impl` | `CalorieFormServiceImpl` |
| 本体 | `dashboard.healthinfo.service` | `HealthFileStorageService`、`HealthHistoryViewService` |
| 本体 | `dashboard.healthinfo.service.impl` | `HealthFileStorageServiceImpl`、`HealthHistoryViewServiceImpl` |
| 本体 | `dashboard.inquiry.service` | `InquiryFormService` |
| 本体 | `dashboard.inquiry.service.impl` | `InquiryFormServiceImpl` |
| 本体 | `dashboard.login.service` | `LoginViewService` |
| 本体 | `dashboard.login.service.impl` | `LoginViewServiceImpl` |
| 本体 | `dashboard.news.service` | `NewsListService` |
| 本体 | `dashboard.news.service.impl` | `NewsListServiceImpl` |
| 本体 | `dashboard.user.service` | `RecoveryFormService`、`UserFormService` |
| 本体 | `dashboard.user.service.impl` | `RecoveryFormServiceImpl`、`UserFormServiceImpl` |
| 本体 | `root.contents.appuser.service` | `AppUserEditService` |
| 本体 | `root.contents.appuser.service.impl` | `AppUserEditServiceImpl` |
| 本体 | `root.contents.healthinfo.service` | `HealthEditService` |
| 本体 | `root.contents.healthinfo.service.impl` | `HealthEditServiceImpl` |
| 本体 | `root.contents.note.service` | `NoteService` |
| 本体 | `root.contents.note.service.impl` | `NoteServiceImpl` |
| 本体 | `root.contents.tools.service` | `MasterService` |
| 本体 | `root.contents.tools.service.impl` | `MasterServiceImpl` |
| 本体 | `root.contents.top.service` | `TopService` |
| 本体 | `root.contents.top.service.impl` | `TopServiceImpl` |
| 本体 | `root.contents.user.service` | `AdministratorRegistrationApiService`、`AdministratorUpdateApiService`、`AdministratorViewService` |
| 本体 | `root.contents.user.service.impl` | `AdministratorRegistrationApiServiceImpl`、`AdministratorUpdateApiServiceImpl`、`AdministratorViewServiceImpl` |
| テスト | `api` | `ApiArchitectureTest` |
| テスト | `batch` | `BatchArchitectureTest` |
| テスト | `business` | `BusinessArchitectureTest` |
| テスト | `business.appuser.service.impl` | `AppUserMaintenanceServiceTest` |
| テスト | `business.healthinfo.service.impl` | `HealthRecordServiceTest`、`HealthSubmissionServiceTest` |
| テスト | `business.inquiry.service.impl` | `InquiryWorkflowServiceTest` |
| テスト | `business.login.service.impl` | `LoginOverviewServiceTest` |
| テスト | `business.news.service.impl` | `NewsMaintenanceServiceTest` |
| テスト | `business.note.service.impl` | `NoteManagementServiceTest` |
| テスト | `business.top.service.impl` | `RegistrationSummaryServiceTest` |
| テスト | `business.user.service.impl` | `AdministratorWriteTest` |
| テスト | `common` | `CommonArchitectureTest` |
| テスト | `dashboard` | `DashboardArchitectureTest` |
| テスト | `db` | `DbArchitectureTest` |
| テスト | `root` | `RootArchitectureTest` |
| テスト | `root.contents.note.service.impl` | `NoteServiceTestFactory` |
