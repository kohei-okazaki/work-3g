package jp.co.ha.business.top.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.top.service.RegistrationSummaryService;
import jp.co.ha.db.dto.CompositeMonthlyRegData;

/**
 * 利用者と健康情報の登録件数集計の実装。
 *
 * @version 1.0.0
 */
@Service
public class RegistrationSummaryServiceImpl implements RegistrationSummaryService {

    /** ダッシュボード利用者の日別登録件数を取得するサービス */
    private final DashboardUserInfoSearchService dashboardUserInfoSearchService;
    /** 健康情報の日別登録件数を取得するサービス */
    private final HealthInfoSearchService healthInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserInfoSearchService
     *     ダッシュボード利用者の日別登録件数を取得するサービス
     * @param healthInfoSearchService
     *     健康情報の日別登録件数を取得するサービス
     */
    public RegistrationSummaryServiceImpl(DashboardUserInfoSearchService dashboardUserInfoSearchService,
            HealthInfoSearchService healthInfoSearchService) {
        this.dashboardUserInfoSearchService = dashboardUserInfoSearchService;
        this.healthInfoSearchService = healthInfoSearchService;
    }

    @Override
    public List<CompositeMonthlyRegData> dashboardUserRegistrations(LocalDateTime from, LocalDateTime to) {
        return dashboardUserInfoSearchService.findMonthly(from, to);
    }

    @Override
    public List<CompositeMonthlyRegData> healthInfoRegistrations(LocalDateTime from, LocalDateTime to) {
        return healthInfoSearchService.findMonthly(from, to);
    }
}
