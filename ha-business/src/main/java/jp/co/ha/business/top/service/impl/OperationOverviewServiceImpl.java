package jp.co.ha.business.top.service.impl;

import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.top.dto.OperationSummary;
import jp.co.ha.business.top.dto.RecentOperations;
import jp.co.ha.business.top.service.OperationOverviewService;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.BatchJobExecutionMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.InquiryManagementMapper;

/**
 * 集計の期間と最新履歴の件数を決め、各運用情報を読み取り専用で取得する。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true)
public class OperationOverviewServiceImpl implements OperationOverviewService {

    /** 直近の履歴を取得する各検索の上限 */
    private static final int RECENT_LIMIT = 5;

    /** 未削除の一般利用者数の照会 */
    private final DashboardUserInfoSearchService dashboardUserInfoSearchService;
    /** 健康情報の登録日時による集計 */
    private final HealthInfoMapper healthInfoMapper;
    /** API の通信件数とエラー履歴 */
    private final ApiLogMapper apiLogMapper;
    /** ジョブ実行単位の集計と履歴 */
    private final BatchJobExecutionMapper batchJobExecutionMapper;
    /** 問い合わせ本文を含めない概要の検索 */
    private final InquiryManagementMapper inquiryManagementMapper;

    /**
     * 運用概要に使用する検索処理を受け取る。
     *
     * @param dashboardUserInfoSearchService
     *     一般利用者の検索
     * @param healthInfoMapper
     *     健康情報の検索
     * @param apiLogMapper
     *     API 通信ログの検索
     * @param batchJobExecutionMapper
     *     ジョブ実行履歴の検索
     * @param inquiryManagementMapper
     *     問い合わせの検索
     */
    OperationOverviewServiceImpl(DashboardUserInfoSearchService dashboardUserInfoSearchService,
            HealthInfoMapper healthInfoMapper, ApiLogMapper apiLogMapper,
            BatchJobExecutionMapper batchJobExecutionMapper, InquiryManagementMapper inquiryManagementMapper) {
        this.dashboardUserInfoSearchService = dashboardUserInfoSearchService;
        this.healthInfoMapper = healthInfoMapper;
        this.apiLogMapper = apiLogMapper;
        this.batchJobExecutionMapper = batchJobExecutionMapper;
        this.inquiryManagementMapper = inquiryManagementMapper;
    }

    @Override
    public OperationSummary summary() {
        var from = DateTimeUtil.getSysDate().toLocalDate().atStartOfDay();
        var until = from.plusDays(1);
        return new OperationSummary(dashboardUserInfoSearchService.countBySeqUserId(null),
                healthInfoMapper.countActiveRegisteredBetween(from, until),
                apiLogMapper.countActiveErrorsBetween(from, until),
                batchJobExecutionMapper.countFailedBetween(from, until));
    }

    @Override
    public List<CompositeMonthlyRegData> apiRequests(YearMonth month) {
        var from = month.atDay(1).atStartOfDay();
        return apiLogMapper.selectDailyRequestCounts(from, from.plusMonths(1));
    }

    @Override
    public RecentOperations recent() {
        return new RecentOperations(inquiryManagementMapper.findRecentActive(RECENT_LIMIT),
                batchJobExecutionMapper.findRecentExecutions(RECENT_LIMIT),
                apiLogMapper.findRecentErrors(RECENT_LIMIT));
    }
}
