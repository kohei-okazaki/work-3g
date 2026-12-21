package jp.co.ha.business.login.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.UserHealthGoalSelectService;
import jp.co.ha.business.healthinfo.service.HealthInfoCalcService;
import jp.co.ha.business.healthinfo.type.HealthInfoStatus;
import jp.co.ha.business.login.calculator.HealthAnalysisCalculator;
import jp.co.ha.business.login.dto.AnalysisPeriod;
import jp.co.ha.business.login.dto.HealthAnalysis;
import jp.co.ha.business.login.service.LoginOverviewService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * ログイン後の登録状況と目標の取得の実装。
 *
 * @version 1.0.0
 */
@Service
public class LoginOverviewServiceImpl implements LoginOverviewService {

    /** トップ画面のグラフに表示する最新 10 件の検索条件 */
    private static final SelectOption SELECT_OPTION = new SelectOptionBuilder()
            .orderBy("HEALTH_INFO_REG_DATE", DESC)
            .orderBy("SEQ_HEALTH_INFO_ID", DESC).limit(10).build();
    /** 最新の測定値と前回との差を表示するための最新 2 件の検索条件 */
    private static final SelectOption SELECT_OPTION_LATEST = new SelectOptionBuilder()
            .orderBy("HEALTH_INFO_REG_DATE", DESC).limit(2).build();

    /** 期間分析用の日次値の検索 */
    private final HealthInfoMapper healthInfoMapper;
    /** 本人の健康情報検索 */
    private final HealthInfoSearchService healthInfoSearchService;
    /** 目標の検索 */
    private final UserHealthGoalSelectService userHealthGoalSelectService;
    /** 体重増減の判定 */
    private final HealthInfoCalcService healthInfoCalcService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoSearchService
     *     本人の健康情報検索
     * @param userHealthGoalSelectService
     *     目標の検索
     * @param healthInfoCalcService
     *     体重増減の判定
     * @param healthInfoMapper
     *     日次値の検索
     */
    LoginOverviewServiceImpl(HealthInfoSearchService healthInfoSearchService,
            UserHealthGoalSelectService userHealthGoalSelectService,
            HealthInfoCalcService healthInfoCalcService, HealthInfoMapper healthInfoMapper) {
        this.healthInfoMapper = healthInfoMapper;
        this.healthInfoSearchService = healthInfoSearchService;
        this.userHealthGoalSelectService = userHealthGoalSelectService;
        this.healthInfoCalcService = healthInfoCalcService;
    }

    @Override
    public List<HealthInfo> latest(Long seqUserId) {
        return healthInfoSearchService.findBySeqUserId(seqUserId, SELECT_OPTION_LATEST);
    }

    @Override
    public List<HealthInfo> graph(Long seqUserId) {
        return healthInfoSearchService.findBySeqUserId(seqUserId, SELECT_OPTION);
    }

    @Override
    public UserHealthGoal goal(Long seqUserId) {
        return userHealthGoalSelectService.findEnableById(seqUserId).orElse(null);
    }

    @Override
    public HealthAnalysis analyze(Long seqUserId, AnalysisPeriod period, HealthInfo latest, UserHealthGoal goal) {
        var date = latest.getHealthInfoRegDate().toLocalDate();
        var rows = healthInfoMapper.findDailyMeasurements(seqUserId, period.queryStart(),
                period.end().plusDays(1), date.withDayOfMonth(1).minusMonths(1), date);
        return HealthAnalysisCalculator.calculate(period, rows, latest, goal);
    }

    @Override
    public boolean needsNotice(Long seqUserId) {
        LocalDateTime now = DateTimeUtil.getSysDate();
        return healthInfoSearchService.countBySeqUserIdBetweenHealthInfoRegDate(seqUserId,
                DateTimeUtil.getStartDay(now), DateTimeUtil.getEndDay(now)) == 0;
    }

    @Override
    public HealthInfoStatus status(BigDecimal latest, BigDecimal previous) {
        return healthInfoCalcService.getHealthInfoStatus(latest, previous);
    }

    @Override
    public BigDecimal difference(BigDecimal target, BigDecimal latest) {
        return target.subtract(latest);
    }
}
