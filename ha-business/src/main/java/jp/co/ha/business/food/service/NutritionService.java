package jp.co.ha.business.food.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.AiHealthInvalidationService;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.calculator.NutritionCalculator;
import jp.co.ha.business.food.dto.NutritionSummary;
import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.dto.NutritionTargets;
import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.db.entity.NutritionGoal;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.MealDetailMapper;
import jp.co.ha.db.mapper.MealNutritionMapper;
import jp.co.ha.db.mapper.NutritionGoalMapper;

/**
 * 認証本人の日別目標と、食事を確定した時点の成分による期間比較を管理する。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class NutritionService {

    /** 食事日と目標の適用日を切り替える時間帯 */
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    /** 所有者の有効性確認 */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;
    /** 元記録と同時に分析結果を失効させる処理 */
    private final AiHealthInvalidationService invalidationService;
    /** 適用目標の履歴 */
    private final NutritionGoalMapper nutritionGoalMapper;
    /** 記録日の明細と出典 */
    private final MealDetailMapper mealDetailMapper;
    /** 登録時の成分別小計 */
    private final MealNutritionMapper mealNutritionMapper;

    /**
     * 所有者、目標、食事、出典の操作を受け取る。
     *
     * @param invalidationService
     *     元記録変更に伴う分析の失効
     * @param dashboardUserInfoMapper
     *     一般利用者
     * @param nutritionGoalMapper
     *     摂取目標
     * @param mealDetailMapper
     *     食事明細
     * @param mealNutritionMapper
     *     保存成分
     */
    NutritionService(AiHealthInvalidationService invalidationService,
            DashboardUserInfoMapper dashboardUserInfoMapper, NutritionGoalMapper nutritionGoalMapper,
            MealDetailMapper mealDetailMapper, MealNutritionMapper mealNutritionMapper) {
        this.invalidationService = invalidationService;
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
        this.nutritionGoalMapper = nutritionGoalMapper;
        this.mealDetailMapper = mealDetailMapper;
        this.mealNutritionMapper = mealNutritionMapper;
    }

    /**
     * 指定日の設定を取得し、部分解除された項目を過去の行では補わない。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param date
     *     指定日。省略時は日本時間の当日
     * @return 適用開始日と目標
     * @throws FoodSelectionException
     *     利用者または日付が無効な場合
     */
    public NutritionTargets goals(long seqUserId, LocalDate date) {
        LocalDate day = date == null ? LocalDate.now(TOKYO) : date;
        validateOwnerAndDate(seqUserId, day);
        var settings = nutritionGoalMapper.findEffective(seqUserId, day, day);
        if (settings.isEmpty()) {
            return new NutritionTargets(null, new Goals(null, null, null, null));
        }
        var row = settings.getLast();
        return new NutritionTargets(row.effectiveFrom(),
                new Goals(row.energyKcal(), row.proteinG(), row.fatG(), row.carbohydrateG()));
    }

    /**
     * 本人をロックし、日本時間の当日から適用する4項目をまとめて確定する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param goals
     *     項目ごとの目標。全項目がnullなら解除
     * @return 確定した適用日と設定
     * @throws FoodSelectionException
     *     所有者、目標の範囲または小数桁が無効な場合
     */
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public NutritionTargets saveGoals(long seqUserId, Goals goals) {
        if (seqUserId <= 0 || goals == null || !validAmount(goals.energyKcal(), 0)
                || !validAmount(goals.proteinG(), 1) || !validAmount(goals.fatG(), 1)
                || !validAmount(goals.carbohydrateG(), 1)
                || dashboardUserInfoMapper.lockActiveDashboardUser(seqUserId) == null) {
            throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
        var today = LocalDate.now(TOKYO);
        nutritionGoalMapper.save(new NutritionGoal(seqUserId, today, goals.energyKcal(), goals.proteinG(),
                goals.fatG(), goals.carbohydrateG()));
        invalidationService.goals(seqUserId, today);
        return new NutritionTargets(today, goals);
    }

    /**
     * 指定日を含む日・月曜始まりの週・暦月を、今日までの範囲で集計する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param period
     *     集計単位
     * @param date
     *     期間の起点日
     * @return 登録時の成分と出典を使った集計
     * @throws FoodSelectionException
     *     所有者、集計単位または日付が無効な場合
     */
    public NutritionSummary summary(long seqUserId, Period period, LocalDate date) {
        if (period == null) {
            throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
        validateOwnerAndDate(seqUserId, date);
        var from = switch (period) {
            case DAY -> date;
            case WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> date.withDayOfMonth(1);
        };
        var end = switch (period) {
            case DAY -> date;
            case WEEK -> from.plusDays(6);
            case MONTH -> date.with(TemporalAdjusters.lastDayOfMonth());
        };
        var today = LocalDate.now(TOKYO);
        var to = end.isAfter(today) ? today : end;
        return summarize(seqUserId, from, to, true);
    }

    /**
     * 指定した両端を含む連続日を、出典なしで集計する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param from
     *     初日
     * @param to
     *     末日
     * @return 食事登録時の成分と日別に適用した目標の集計
     * @throws FoodSelectionException
     *     本人または期間が無効な場合
     */
    public NutritionSummary summaryBetween(long seqUserId, LocalDate from, LocalDate to) {
        validateOwnerAndDate(seqUserId, to);
        if (!MealService.validDate(from) || from.isAfter(to)) {
            throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
        return summarize(seqUserId, from, to, false);
    }

    /**
     * 暦と指定範囲で同じ明細数・保存成分・目標履歴を使う。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param from
     *     初日
     * @param to
     *     末日
     * @param includeSources
     *     表示用の出典も取得する場合はtrue
     * @return 日別・期間合計
     */
    private NutritionSummary summarize(long seqUserId, LocalDate from, LocalDate to, boolean includeSources) {
        var counts = mealDetailMapper.countByDate(seqUserId, from, to);
        var rows = mealNutritionMapper.sumByDateAndStatus(seqUserId, from, to);
        var history = nutritionGoalMapper.findEffective(seqUserId, from, to);
        return NutritionCalculator.summarize(from, to, counts, rows, history,
                includeSources ? mealDetailMapper.findSources(seqUserId, from, to) : List.of());
    }

    /**
     * 食事の登録可能日と本人の有効性を照合する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param date
     *     指定日
     * @throws FoodSelectionException
     *     範囲外の日付、存在しない利用者、退会済みの場合
     */
    private void validateOwnerAndDate(long seqUserId, LocalDate date) {
        if (seqUserId <= 0 || !MealService.validDate(date)
                || dashboardUserInfoMapper.findCurrentVersion(seqUserId) == null) {
            throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
    }

    /**
     * 設定時は正の5桁以内とし、単位ごとの小数桁を超える数値は丸めず拒否する。
     *
     * @param value
     *     入力値。未設定はnull
     * @param scale
     *     kcalは0、gは1
     * @return 単位の最小値から最大値までならtrue
     */
    private boolean validAmount(BigDecimal value, int scale) {
        return value == null || value.signum() > 0 && value.scale() <= scale
                && value.compareTo(BigDecimal.valueOf(99999, scale)) <= 0;
    }
}
