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
import jp.co.ha.business.login.service.LoginOverviewService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * ログイン後の登録状況と目標の取得の実装。
 *
 * @version 1.0.0
 */
@Service
public class LoginOverviewServiceImpl implements LoginOverviewService {

    /** 本人の健康情報検索 */
    private final HealthInfoSearchService records;
    /** 目標の検索 */
    private final UserHealthGoalSelectService goals;
    /** 体重増減の判定 */
    private final HealthInfoCalcService calculator;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param records
     *     本人の健康情報検索
     * @param goals
     *     目標の検索
     * @param calculator
     *     体重増減の判定
     */
    public LoginOverviewServiceImpl(HealthInfoSearchService records,
            UserHealthGoalSelectService goals,
            HealthInfoCalcService calculator) {
        this.records = records;
        this.goals = goals;
        this.calculator = calculator;
    }

    @Override
    public List<HealthInfo> latest(Long id) {
        return records.findBySeqUserId(id, SELECT_OPTION_LATEST);
    }

    @Override
    public List<HealthInfo> graph(Long id) {
        return records.findBySeqUserId(id, SELECT_OPTION);
    }

    @Override
    public UserHealthGoal goal(Long id) {
        return goals.findEnableById(id).get();
    }

    @Override
    public boolean needsNotice(Long id) {
        LocalDateTime now = DateTimeUtil.getSysDate();
        return records.countBySeqUserIdBetweenHealthInfoRegDate(id,
                DateTimeUtil.getStartDay(now), DateTimeUtil.getEndDay(now)) == 0;
    }

    @Override
    public HealthInfoStatus status(BigDecimal latest, BigDecimal previous) {
        return calculator.getHealthInfoStatus(latest, previous);
    }

    @Override
    public BigDecimal difference(BigDecimal target, BigDecimal latest) {
        return target.subtract(latest);
    }

    /** トップ画面のグラフに表示する最新 10 件の検索条件 */
    private static final SelectOption SELECT_OPTION = new SelectOptionBuilder()
            .orderBy("HEALTH_INFO_REG_DATE", DESC).limit(10).build();
    /** 最新の測定値と前回との差を表示するための最新 2 件の検索条件 */
    private static final SelectOption SELECT_OPTION_LATEST = new SelectOptionBuilder()
            .orderBy("HEALTH_INFO_REG_DATE", DESC).limit(2).build();
}
