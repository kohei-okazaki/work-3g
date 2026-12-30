package jp.co.ha.business.aihealth.calculator;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Comparison;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Flag;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.IntakeStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.PfcReason;
import jp.co.ha.business.food.calculator.NutritionCalculator;
import jp.co.ha.db.dto.DailyMealCount;
import jp.co.ha.db.dto.DailyNutrientSum;
import jp.co.ha.db.entity.NutritionGoal;

/**
 * 未記録をゼロとせず、成分の完全性・期間途中の改定・適用開始と解除を検証する。
 *
 * @version 1.0.0
 */
public class AiNutritionCalculatorTest {

    /** 連続7日の初日 */
    private static final LocalDate FROM = LocalDate.of(2024, 2, 27);
    /** 連続7日の末日 */
    private static final LocalDate TO = FROM.plusDays(6);

    /** 食事のない5日を分母に含めず、目標比較と平均差は表示前の精度を使う。 */
    @Test
    void comparesOnlyCompleteRecordedDays() {
        var first = new NutritionGoal(7, FROM.minusDays(1), BigDecimal.valueOf(200), BigDecimal.TEN,
                null, BigDecimal.TEN);
        var changed = new NutritionGoal(7, TO.minusDays(1), BigDecimal.valueOf(100), BigDecimal.ONE,
                BigDecimal.ONE, null);
        var current = NutritionCalculator.summarize(FROM, TO,
                List.of(new DailyMealCount(FROM, 1), new DailyMealCount(TO, 1)),
                List.of(amount(FROM, "ENERC_KCAL", "VALUE", "201.48"), amount(TO, "ENERC_KCAL", "VALUE", "99.50"),
                        amount(FROM, "PROT-", "ESTIMATED", "8.0"), amount(TO, "PROT-", "VALUE", "2.0"),
                        amount(FROM, "FAT-", "VALUE", "4.0"), amount(TO, "FAT-", "ZERO", "0"),
                        amount(FROM, "CHOCDF-", "VALUE", "5.0"), amount(TO, "CHOCDF-", "VALUE", "1.0"),
                        amount(FROM, "FIB-", "VALUE", "1.65"), amount(TO, "FIB-", "VALUE", "1.65"),
                        amount(FROM, "NACL_EQ", "ESTIMATED_ZERO", "0"), amount(TO, "NACL_EQ", "ZERO", "0")),
                List.of(first, changed), List.of());
        var day = FROM.minusDays(1);
        var previous = NutritionCalculator.summarize(FROM.minusDays(7), day, List.of(new DailyMealCount(day, 1)),
                List.of(amount(day, "ENERC_KCAL", "VALUE", "100.51")), List.of(), List.of());
        var report = AiNutritionCalculator.calculate(current, previous, 2, 1);
        assertEquals(1, report.mealsChange());
        var energy = report.energyKcal();
        assertEquals(BigDecimal.valueOf(301), energy.total());
        assertEquals(BigDecimal.valueOf(150), energy.average());
        assertEquals(BigDecimal.valueOf(50), energy.averageChange());
        assertEquals(7, energy.target().days());
        assertEquals(2, energy.target().recordedDays());
        assertEquals(BigDecimal.valueOf(100), energy.target().endDaily());
        assertEquals(BigDecimal.valueOf(300), energy.target().total());
        assertEquals(BigDecimal.ONE, energy.target().difference());
        assertEquals(new BigDecimal("100.3"), energy.target().achievementPct());
        assertEquals(Comparison.ABOVE, energy.target().comparison());
        assertEquals(Comparison.BELOW, report.proteinG().target().comparison());
        assertEquals(List.of(Flag.ESTIMATED), report.proteinG().flags());
        assertNull(report.proteinG().averageChange());
        assertEquals(2, report.fatG().target().days());
        assertEquals(1, report.fatG().target().recordedDays());
        assertNull(report.fatG().target().achievementPct());
        assertNull(report.carbohydrateG().target().endDaily());
        assertNull(report.carbohydrateG().target().total());
        assertEquals(new BigDecimal("1.7"), report.fiberG().average());
        assertEquals(new BigDecimal("0.0"), report.saltG().total());
        assertEquals(List.of(Flag.ESTIMATED_ZERO), report.saltG().flags());
        assertEquals(new BigDecimal("40.0"), report.pfc().proteinPct());
        assertEquals(new BigDecimal("36.0"), report.pfc().fatPct());
        assertEquals(new BigDecimal("24.0"), report.pfc().carbohydratePct());
        assertNull(report.pfc().reason());
    }

    /** 食品3明細で1食。部分集計の既知分は送らず、単位違いの値を混ぜない。 */
    @Test
    void hidesIncompleteValuesAndPreservesReasons() {
        var current = NutritionCalculator.summarize(FROM, TO, List.of(new DailyMealCount(FROM, 3)),
                List.of(amount(FROM, "PROT-", "VALUE", "30"), amount(FROM, "PROT-", "TRACE", null),
                        amount(FROM, "PROT-", "UNMEASURED", null),
                        amount(FROM, "FIB-", "ESTIMATED_TRACE", null),
                        new DailyNutrientSum(FROM, "NACL_EQ", "別単位", "mg", 2, "VALUE", 3, BigDecimal.TEN)),
                List.of(new NutritionGoal(7, FROM, null, BigDecimal.TEN, null, null)), List.of());
        var previous = NutritionCalculator.summarize(FROM.minusDays(7), FROM.minusDays(1),
                List.of(), List.of(), List.of(), List.of());
        var report = AiNutritionCalculator.calculate(current, previous, 1, 0);
        assertNull(report.mealsChange());
        var protein = report.proteinG();
        assertEquals(IntakeStatus.PARTIAL, protein.status());
        assertEquals(1, protein.knownCount());
        assertEquals(3, protein.itemCount());
        assertEquals(List.of(Flag.TRACE, Flag.UNMEASURED), protein.flags());
        assertNull(protein.average());
        assertNull(protein.total());
        assertNull(protein.averageChange());
        assertNull(protein.target().comparison());
        assertNull(protein.target().difference());
        assertEquals(IntakeStatus.UNKNOWN, report.fiberG().status());
        assertEquals(List.of(Flag.ESTIMATED_TRACE, Flag.MISSING), report.fiberG().flags());
        assertNull(report.saltG().total());
        assertEquals(List.of(Flag.MISSING), report.saltG().flags());
        assertEquals(PfcReason.INCOMPLETE, report.pfc().reason());
        assertNull(report.pfc().fatPct());
    }

    /** 数値ゼロは完全な記録として残し、PFCの分母がゼロなら比率だけを空にする。 */
    @Test
    void distinguishesZeroAndMissing() {
        var current = NutritionCalculator.summarize(FROM, TO, List.of(new DailyMealCount(FROM, 1)),
                List.of(amount(FROM, "ENERC_KCAL", "VALUE", "200"), amount(FROM, "PROT-", "ZERO", "0"),
                        amount(FROM, "FAT-", "ZERO", "0"), amount(FROM, "CHOCDF-", "ZERO", "0")),
                List.of(new NutritionGoal(7, FROM, BigDecimal.valueOf(200), null, null, null)), List.of());
        var before = NutritionCalculator.summarize(FROM.minusDays(7), FROM.minusDays(1),
                List.of(), List.of(), List.of(), List.of());
        var report = AiNutritionCalculator.calculate(current, before, 1, 0);
        assertEquals(Comparison.EQUAL, report.energyKcal().target().comparison());
        assertEquals(PfcReason.ZERO_ENERGY, report.pfc().reason());
        assertEquals(IntakeStatus.COMPLETE, report.fatG().status());
        assertEquals(new BigDecimal("0.0"), report.fatG().average());
        assertNull(report.fatG().target());
        assertNull(report.pfc().proteinPct());
    }

    /**
     * 保存された成分の数値状態と単位を持つ日別集計行を用意する。
     *
     * @param day
     *     記録日
     * @param code
     *     成分コード
     * @param status
     *     数値状態
     * @param value
     *     未丸め合計。非数値ならnull
     * @return 日別成分
     */
    private DailyNutrientSum amount(LocalDate day, String code, String status, String value) {
        boolean energy = "ENERC_KCAL".equals(code);
        return new DailyNutrientSum(day, code, code, energy ? "kcal" : "g", energy ? 0 : 1,
                status, 1, value == null ? null : new BigDecimal(value));
    }
}
