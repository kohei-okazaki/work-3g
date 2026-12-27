package jp.co.ha.business.login.service;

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
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * ログイン後の登録状況と目標の取得。
 *
 * @version 1.0.0
 */
@Service
public class LoginOverviewService {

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
    LoginOverviewService(HealthInfoSearchService healthInfoSearchService,
            UserHealthGoalSelectService userHealthGoalSelectService,
            HealthInfoCalcService healthInfoCalcService, HealthInfoMapper healthInfoMapper) {
        this.healthInfoMapper = healthInfoMapper;
        this.healthInfoSearchService = healthInfoSearchService;
        this.userHealthGoalSelectService = userHealthGoalSelectService;
        this.healthInfoCalcService = healthInfoCalcService;
    }

    /**
     * 直近二回の登録を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 新しい順の健康情報
     */
    public List<HealthInfo> latest(Long seqUserId) {
        return healthInfoSearchService.findBySeqUserId(seqUserId, SELECT_OPTION_LATEST);
    }

    /**
     * グラフ対象の直近十件を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return グラフの対象
     */
    public List<HealthInfo> graph(Long seqUserId) {
        return healthInfoSearchService.findBySeqUserId(seqUserId, SELECT_OPTION);
    }

    /**
     * 有効な目標を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 利用者の目標。未設定ならnull
     */
    public UserHealthGoal goal(Long seqUserId) {
        return userHealthGoalSelectService.findEnableById(seqUserId).orElse(null);
    }

    /**
     * 本人の最新記録と表示期間の統計を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param period
     *     表示期間
     * @param latest
     *     本人の最新記録
     * @param goal
     *     現在の目標。未設定ならnull
     * @return 期間統計と比較結果
     */
    public HealthAnalysis analyze(Long seqUserId, AnalysisPeriod period, HealthInfo latest, UserHealthGoal goal) {
        var date = latest.getHealthInfoRegDate().toLocalDate();
        var rows = healthInfoMapper.findDailyMeasurements(seqUserId, period.queryStart(),
                period.end().plusDays(1), date.withDayOfMonth(1).minusMonths(1), date);
        return HealthAnalysisCalculator.calculate(period, rows, latest, goal);
    }

    /**
     * 本日の登録状況を判定する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 未登録の場合は true
     */
    public boolean needsNotice(Long seqUserId) {
        LocalDateTime now = DateTimeUtil.getSysDate();
        return healthInfoSearchService.countBySeqUserIdBetweenHealthInfoRegDate(seqUserId,
                DateTimeUtil.getStartDay(now), DateTimeUtil.getEndDay(now)) == 0;
    }

    /**
     * 登録時と同じ体重増減区分を判定する。
     *
     * @param latest
     *     最新体重
     * @param previous
     *     前回体重
     * @return 増減区分
     */
    public HealthInfoStatus status(BigDecimal latest, BigDecimal previous) {
        return healthInfoCalcService.getHealthInfoStatus(latest, previous);
    }

    /**
     * 入力精度を維持して体重差を求める。
     *
     * @param target
     *     比較対象
     * @param latest
     *     最新体重
     * @return 符号付き体重差
     */
    public BigDecimal difference(BigDecimal target, BigDecimal latest) {
        return target.subtract(latest);
    }
}
