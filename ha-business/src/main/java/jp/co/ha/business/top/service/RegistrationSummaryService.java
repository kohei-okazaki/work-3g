package jp.co.ha.business.top.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.db.dto.CompositeMonthlyRegData;

/**
 * 利用者と健康情報の登録件数集計。
 *
 * @version 1.0.0
 */
@Service
public class RegistrationSummaryService {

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
    public RegistrationSummaryService(DashboardUserInfoSearchService dashboardUserInfoSearchService,
            HealthInfoSearchService healthInfoSearchService) {
        this.dashboardUserInfoSearchService = dashboardUserInfoSearchService;
        this.healthInfoSearchService = healthInfoSearchService;
    }

    /**
     * ダッシュボード利用者の登録件数を日別に集計する。
     *
     * @param from
     *     集計開始日時
     * @param to
     *     集計終了日時
     * @return 対象期間の日別登録件数
     */
    public List<CompositeMonthlyRegData> dashboardUserRegistrations(LocalDateTime from, LocalDateTime to) {
        return dashboardUserInfoSearchService.findMonthly(from, to);
    }

    /**
     * 健康情報の登録件数を日別に集計する。
     *
     * @param from
     *     集計開始日時
     * @param to
     *     集計終了日時
     * @return 対象期間の日別登録件数
     */
    public List<CompositeMonthlyRegData> healthInfoRegistrations(LocalDateTime from, LocalDateTime to) {
        return healthInfoSearchService.findMonthly(from, to);
    }
}
