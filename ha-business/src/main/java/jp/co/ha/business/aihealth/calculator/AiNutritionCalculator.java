package jp.co.ha.business.aihealth.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Comparison;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Flag;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.IntakeStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Nutrient;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Nutrition;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Pfc;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.PfcReason;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Target;
import jp.co.ha.business.food.dto.NutritionSummary;
import jp.co.ha.business.food.dto.NutritionSummary.Total;

/**
 * 栄養集計から単位を含めて許可した6成分だけを選び、不完全な数値を除く。
 *
 * @version 1.0.0
 */
public final class AiNutritionCalculator {

    /** 計算処理は状態を共有しない。 */
    private AiNutritionCalculator() {
    }

    /**
     * 栄養成分の件数と親の食数を区別してまとめる。
     *
     * @param current
     *     今回の集計
     * @param previous
     *     前期間の集計
     * @param meals
     *     今回の食数
     * @param previousMeals
     *     前期間の食数
     * @return 保存した成分の完全な統計と不足理由
     */
    public static Nutrition calculate(NutritionSummary current, NutritionSummary previous, int meals, int previousMeals) {
        var pfc = current.pfc();
        return new Nutrition(meals, meals == 0 || previousMeals == 0 ? null : meals - previousMeals,
                nutrient("ENERC_KCAL", "kcal", current, previous), nutrient("PROT-", "g", current, previous),
                nutrient("FAT-", "g", current, previous), nutrient("CHOCDF-", "g", current, previous),
                nutrient("FIB-", "g", current, previous), nutrient("NACL_EQ", "g", current, previous),
                new Pfc(pfc.proteinPct(), pfc.fatPct(), pfc.carbohydratePct(),
                        pfc.reason() == null ? null : PfcReason.valueOf(pfc.reason())));
    }

    /**
     * 日平均差は丸めた平均同士を引かず、保存値の合計と記録日数から求める。
     *
     * @param code
     *     固定の成分コード
     * @param unit
     *     固定の単位
     * @param current
     *     今回の集計
     * @param previous
     *     前期間の集計
     * @return 比較できる成分値と目標
     */
    private static Nutrient nutrient(String code, String unit, NutritionSummary current, NutritionSummary previous) {
        var now = select(current.totals(), code, unit);
        var before = select(previous.totals(), code, unit);
        var status = IntakeStatus.valueOf(now.status());
        var previousStatus = IntakeStatus.valueOf(before.status());
        boolean complete = status == IntakeStatus.COMPLETE;
        BigDecimal change = null;
        if (complete && previousStatus == IntakeStatus.COMPLETE) {
            var days = BigDecimal.valueOf(current.recordedDays());
            var previousDays = BigDecimal.valueOf(previous.recordedDays());
            change = now.total().multiply(previousDays).subtract(before.total().multiply(days))
                    .divide(days.multiply(previousDays), now.scale(), RoundingMode.HALF_UP);
        }
        return new Nutrient(status, previousStatus, now.knownCount(), now.itemCount(),
                now.flags().stream().map(Flag::valueOf).toList(),
                complete ? now.total().setScale(now.scale(), RoundingMode.HALF_UP) : null,
                now.average(), change, target(now, current));
    }

    /**
     * 栄養計算が欠測時にも用意する主要成分を、保存時の単位まで照合する。
     *
     * @param totals
     *     日別または期間別の成分一覧
     * @param code
     *     成分コード
     * @param unit
     *     単位
     * @return 該当する成分
     */
    private static Total select(List<Total> totals, String code, String unit) {
        return totals.stream().filter(t -> code.equals(t.code()) && unit.equals(t.unit())).findFirst().orElseThrow();
    }

    /**
     * 目標の設定日数と記録日への適用日数を区別し、比較は丸める前に行う。
     *
     * @param total
     *     当該成分の合計
     * @param summary
     *     日別に適用された目標を含む集計
     * @return 期間内の目標。全日未設定はnull
     */
    private static Target target(Total total, NutritionSummary summary) {
        int days = 0;
        int recorded = 0;
        BigDecimal endDaily = null;
        for (var day : summary.days()) {
            var daily = select(day.totals(), total.code(), total.unit());
            endDaily = daily.goal();
            if (endDaily != null) {
                days++;
                if (daily.itemCount() > 0) {
                    recorded++;
                }
            }
        }
        if (days == 0) {
            return null;
        }
        Comparison comparison = null;
        if (total.achievementRate() != null) {
            int sign = total.total().compareTo(total.goal());
            comparison = sign < 0 ? Comparison.BELOW : sign > 0 ? Comparison.ABOVE : Comparison.EQUAL;
        }
        return new Target(days, recorded, endDaily, total.goal(), total.difference(), total.achievementRate(), comparison);
    }
}
