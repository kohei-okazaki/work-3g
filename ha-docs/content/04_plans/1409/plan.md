# 1409 統合計画と旧クラス一覧

[受入条件](spec.md) · [検証記録](tasks.md)

規約と ArchUnit を先に改訂し、共通契約、CRUD、機能用、一般 API、Dashboard、管理 API、Batch の順に確認する。ha-db と ha-batch に独自 Service はない。クラス名は変更前のもの。統合行では実装クラスを削除し、インターフェースと同じ場所・名前の具象クラスに処理を移す。改名行は末尾の Impl を外す。

- 型で注入される既定の Bean 名は末尾の Impl が外れる。明示名のファイル入出力 5 件と管理者認証、暗号処理の Qualifier を維持する。旧名の文字列による検索、実装名や impl に限定したポイントカットはない。
- DB 操作のアノテーション、外部 API 呼び出し、管理 Controller のポイントカット、トランザクションの伝播・分離を変えない。プロキシ対象を継承可能に保つ。構成・DB 移行は不要。復旧時はクリーンビルドした変更前のアプリを使用する。
- テストの直接生成、注入、モック、同一パッケージからの参照も移す。起動、ロールバック、入出力の選択、ArchUnit、全 Java 検証と関連結合テスト、現行文書のリンク・静的生成を確認する。

## 調査結果

| モジュール | インターフェース | 実装クラス | 実装数 | 対応方針 | 判断理由 |
| --- | --- | --- | ---: | --- | --- |
| ha-common | CsvUploadService | HealthInfoCsvUploadServiceImpl | 1 | 維持 | 汎用の読込とアプリ固有の行変換を分ける default メソッド付き契約 |
| ha-common | CsvDownloadService | HealthInfoCsvDownloadServiceImpl、HealthInfoReferCsvDownloadServiceImpl | 2 | 維持 | 登録用と照会用を修飾子で選択 |
| ha-common | ExcelDownloadService | HealthInfoExcelDownloadServiceImpl、HealthInfoReferExcelDownloadServiceImpl | 2 | 維持 | 帳票ごとの実装 |
| ha-api | BaseAppApiService | HealthInfoRegistApiServiceImpl、HealthInfoReferenceApiServiceImpl | 2 | 維持 | 登録と照会で共通の検証・実行契約 |
| ha-api | HealthInfoReferenceApiService | HealthInfoReferenceApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-api | HealthInfoRegistApiService | HealthInfoRegistApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-api | WorkoutApiService | WorkoutApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-business | ApiLogSearchService | ApiLogSearchServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | BreathingCapacityCalculationService | BreathingCapacityCalculationServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | CalorieCalculationService | CalorieCalculationServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | DashboardUserEditService | DashboardUserEditServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | DashboardUserListService | DashboardUserListServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | ApiLogCreateService | ApiLogCreateServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | BmiRangeMtSearchService | BmiRangeMtSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | DashboardUserInfoSearchService | DashboardUserInfoSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | DashboardUserInfoWriteService | DashboardUserInfoWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | DashboardUserRecoveryCreateService | DashboardUserRecoveryCreateServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | DashboardUserRecoveryDeleteService | DashboardUserRecoveryDeleteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | DashboardUserRecoverySearchService | DashboardUserRecoverySearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | DashboardUserRecoveryUpdateService | DashboardUserRecoveryUpdateServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | HealthInfoFileSettingSearchService | HealthInfoFileSettingSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | HealthInfoFileSettingWriteService | HealthInfoFileSettingWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | HealthInfoSearchService | HealthInfoSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | HealthInfoWriteService | HealthInfoWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | InquiryManagementSelectService | InquiryManagementSelectServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | InquiryManagementWriteService | InquiryManagementWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | InquiryTypeMtSearchService | InquiryTypeMtSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | NewsInfoSearchService | NewsInfoSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | NewsInfoWriteService | NewsInfoWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | RootLoginInfoSearchService | RootLoginInfoSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | RootLoginInfoWriteService | RootLoginInfoWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | RootRoleMtSearchService | RootRoleMtSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | RootUserNoteInfoSearchService | RootUserNoteInfoSearchServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | RootUserNoteInfoWriteService | RootUserNoteInfoWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | RootUserRoleDetailMtWriteService | RootUserRoleDetailMtWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | RootUserRoleMngMtCreateService | RootUserRoleMngMtCreateServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | UserHealthGoalSelectService | UserHealthGoalSelectServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | UserHealthGoalWriteService | UserHealthGoalWriteServiceImpl | 1 | 統合 | 共通 CRUDの単一実装 |
| ha-business | FoodExportService | FoodExportServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | FoodImportService | FoodImportServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | FoodReferenceService | FoodReferenceServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | AdminHealthQueryService | AdminHealthQueryServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | HealthApiAccessService | HealthApiAccessServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | HealthApiKeyService | HealthApiKeyServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | HealthHistoryService | HealthHistoryServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | HealthInfoCalcService | HealthInfoCalcServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | HealthRecordService | HealthRecordServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | HealthRegistrationService | HealthRegistrationServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | HealthRevisionService | HealthRevisionServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | HealthSubmissionService | HealthSubmissionServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | InquiryManagementService | InquiryManagementServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | InquiryWorkflowService | InquiryWorkflowServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | BatchJobSearchService | BatchJobSearchServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | DashboardLoginVersionService | DashboardLoginVersionServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | LoginOverviewService | LoginOverviewServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | NewsMaintenanceService | NewsMaintenanceServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | NewsPublicationService | NewsPublicationServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | NoteManagementService | NoteManagementServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | DashboardUserRecoveryService | DashboardUserRecoveryServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | RecoveryMailQueueService | RecoveryMailQueueServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | InquiryStatusMtSearchService | InquiryStatusMtSearchServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | RoleCatalogService | RoleCatalogServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | OperationOverviewService | OperationOverviewServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | RegistrationSummaryService | RegistrationSummaryServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | DashboardAuthenticationAttemptService | DashboardAuthenticationAttemptServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | DashboardUserRegistrationService | DashboardUserRegistrationServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | DashboardUserService | DashboardUserServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | RootUserQueryService | RootUserQueryServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | RootUserRegistrationService | RootUserRegistrationServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | RootUserUpdateService | RootUserUpdateServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-business | WorkoutService | WorkoutServiceImpl | 1 | 統合 | 業務の単一実装 |
| ha-dashboard | BreathingCapacityService | BreathingCapacityServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | CalorieCalcService | CalorieCalcServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | HealthFileStorageService | HealthFileStorageServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | 上記の入出力契約 | HealthInfoCsvDownloadServiceImpl | 1 | 改名 | 用途別の Bean 名を維持 |
| ha-dashboard | 上記の入出力契約 | HealthInfoCsvUploadServiceImpl | 1 | 改名 | 用途別の Bean 名を維持 |
| ha-dashboard | 上記の入出力契約 | HealthInfoExcelDownloadServiceImpl | 1 | 改名 | 用途別の Bean 名を維持 |
| ha-dashboard | HealthInfoFileRegistService | HealthInfoFileRegistServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | HealthInfoGraphService | HealthInfoGraphServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | HealthInfoMailService | HealthInfoMailServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | HealthInfoRefDetailService | HealthInfoRefDetailServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | 上記の入出力契約 | HealthInfoReferCsvDownloadServiceImpl | 1 | 改名 | 用途別の Bean 名を維持 |
| ha-dashboard | 上記の入出力契約 | HealthInfoReferExcelDownloadServiceImpl | 1 | 改名 | 用途別の Bean 名を維持 |
| ha-dashboard | HealthInfoReferenceService | HealthInfoReferenceServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | HealthInfoRegistService | HealthInfoRegistServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | InquiryService | InquiryServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | LoginService | LoginServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | NewsService | NewsServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | DashboardUserApiKeyService | DashboardUserApiKeyServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | RecoveryMailDeliveryService | RecoveryMailDeliveryServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | UserRecoveryService | UserRecoveryServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | UserRegistService | UserRegistServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | UserSettingService | UserSettingServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-dashboard | WorkoutDashboardService | WorkoutDashboardServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | ApiLogListApiService | ApiLogListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | UserDetailsService | AuthServiceImpl | 1 | 改名 | Spring Security の契約 |
| ha-root-api | SessionApiService | SessionApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | DashboardUserEditApiService | DashboardUserEditApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | DashboardUserListApiService | DashboardUserListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | HealthInfoEditApiService | HealthInfoEditApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | HealthInfoListApiService | HealthInfoListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | InquiryEditApiService | InquiryEditApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | InquiryListApiService | InquiryListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | InquiryNoticeApiService | InquiryNoticeApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | JobListApiService | JobListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | NewsDeleteApiService | NewsDeleteApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | NewsEditApiService | NewsEditApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | NewsEntryApiService | NewsEntryApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | NewsListApiService | NewsListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | NoteDeleteApiService | NoteDeleteApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | NoteEditApiService | NoteEditApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | NoteEntryApiService | NoteEntryApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | NoteListApiService | NoteListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | InquiryStatusMtListApiService | InquiryStatusMtListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | RoleMtListApiService | RoleMtListApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | TopApiService | TopApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | RootUserEditApiService | RootUserEditApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | RootUserEntryApiService | RootUserEntryApiServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |
| ha-root-api | RootUserRetrieveService | RootUserRetrieveServiceImpl | 1 | 統合 | アプリ固有の入出力の単一実装 |

## 解消する実装パッケージ

- `jp.co.ha.api.healthinfo.service.impl`
- `jp.co.ha.api.workout.service.impl`
- `jp.co.ha.business.api.service.impl`
- `jp.co.ha.business.breathingcapacity.service.impl`
- `jp.co.ha.business.calorie.service.impl`
- `jp.co.ha.business.dashboarduser.service.impl`
- `jp.co.ha.business.db.crud.impl`
- `jp.co.ha.business.food.service.impl`
- `jp.co.ha.business.healthinfo.service.impl`
- `jp.co.ha.business.inquiry.service.impl`
- `jp.co.ha.business.job.service.impl`
- `jp.co.ha.business.login.service.impl`
- `jp.co.ha.business.news.service.impl`
- `jp.co.ha.business.note.service.impl`
- `jp.co.ha.business.recovery.service.impl`
- `jp.co.ha.business.tools.service.impl`
- `jp.co.ha.business.top.service.impl`
- `jp.co.ha.business.user.service.impl`
- `jp.co.ha.business.workout.service.impl`
- `jp.co.ha.dashboard.breathingcapacity.service.impl`
- `jp.co.ha.dashboard.calorie.service.impl`
- `jp.co.ha.dashboard.healthinfo.service.impl`
- `jp.co.ha.dashboard.inquiry.service.impl`
- `jp.co.ha.dashboard.login.service.impl`
- `jp.co.ha.dashboard.news.service.impl`
- `jp.co.ha.dashboard.user.service.impl`
- `jp.co.ha.dashboard.workout.service.impl`
- `jp.co.ha.root.contents.api.service.impl`
- `jp.co.ha.root.contents.auth.service.impl`
- `jp.co.ha.root.contents.dashboarduser.service.impl`
- `jp.co.ha.root.contents.healthinfo.service.impl`
- `jp.co.ha.root.contents.inquiry.service.impl`
- `jp.co.ha.root.contents.job.service.impl`
- `jp.co.ha.root.contents.news.service.impl`
- `jp.co.ha.root.contents.note.service.impl`
- `jp.co.ha.root.contents.tools.service.impl`
- `jp.co.ha.root.contents.top.service.impl`
- `jp.co.ha.root.contents.user.service.impl`
