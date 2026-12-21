package jp.co.ha.business.login.calculator;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import jp.co.ha.business.login.dto.AnalysisPeriod;
import jp.co.ha.db.dto.DailyMeasurement;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * 暦日境界、欠測、達成方向を検証する。
 *
 * @version 1.0.0
 */
public class HealthAnalysisCalculatorTest {

    /** うるう日の翌日 */
    private static final LocalDate TODAY = LocalDate.of(2024, 3, 1);

    /** 年・月・うるう日を含む日数、上限超過、未来日と日付不正を区別する。 */
    @Test
    void validatesPeriod() {
        assertEquals(366, AnalysisPeriod.resolve("year", null, null, TODAY).days());
        assertEquals(TODAY.minusDays(89), AnalysisPeriod.resolve("90", null, null, TODAY).start());
        assertEquals(30, AnalysisPeriod.resolve(null, null, null, TODAY).days());
        assertEquals(366, AnalysisPeriod.resolve("custom", "2023-03-02", "2024-03-01", TODAY).days());
        assertThrows(IllegalArgumentException.class,
                () -> AnalysisPeriod.resolve("custom", "2023-03-01", "2024-03-01", TODAY));
        assertThrows(IllegalArgumentException.class,
                () -> AnalysisPeriod.resolve("custom", "2024-03-01", "2024-02-29", TODAY));
        assertThrows(IllegalArgumentException.class,
                () -> AnalysisPeriod.resolve("custom", "2024-03-01", "2024-03-02", TODAY));
        assertThrows(DateTimeParseException.class,
                () -> AnalysisPeriod.resolve("custom", "2023-02-29", null, TODAY));
        assertThrows(IllegalArgumentException.class, () -> AnalysisPeriod.resolve("all", null, null, TODAY));
    }

    /** 期間前の値も移動平均に含め、欠測日と窓外の値を除く。 */
    @Test
    void comparesDailyValuesAcrossLeapDay() {
        var period = AnalysisPeriod.resolve("7", null, null, TODAY);
        assertEquals(TODAY.minusDays(35), period.queryStart());
        var rows = List.of(row(36, 90), row(35, 50), row(13, 70), row(12, 64), row(6, 61), row(0, 60));
        var result = HealthAnalysisCalculator.calculate(period, rows, latest(), null);
        assertEquals(2, result.points().size());
        assertEquals(new BigDecimal("28.6"), result.registrationRate());
        assertEquals(new BigDecimal("62.500"), result.points().getFirst().average7());
        assertEquals(new BigDecimal("61.250"), result.points().getFirst().average30());
        assertEquals(new BigDecimal("60.500"), result.points().getLast().average7());
        assertEquals(new BigDecimal("63.750"), result.points().getLast().average30());
        assertEquals(new BigDecimal("60.500"), result.weight().average());
        assertEquals(BigDecimal.valueOf(61), result.weight().maximum());
        assertEquals(BigDecimal.valueOf(60), result.weight().minimum());
        assertEquals(BigDecimal.valueOf(-1), result.weight().change());
        assertEquals(new BigDecimal("-6.500"), result.weight().previousChange());
        assertEquals(new BigDecimal("20.500"), result.bmi().average());
        assertEquals(BigDecimal.valueOf(-1), result.weeklyChange());
        assertEquals(BigDecimal.valueOf(-1), result.monthlyChange());
        assertNull(result.points().getFirst().difference());
        assertNull(result.progress());
    }

    /** 平均同士を丸めてから引いた値と区別できるデータで、小数第3位の精度を確認する。 */
    @Test
    void roundsOnlyTheFinalDifference() {
        var period = AnalysisPeriod.resolve("7", null, null, TODAY);
        var result = HealthAnalysisCalculator.calculate(period, List.of(
                row(9, 60), row(8, 60), new DailyMeasurement(TODAY.minusDays(7), new BigDecimal("60.001"), BigDecimal.TEN),
                new DailyMeasurement(TODAY.minusDays(1), new BigDecimal("60.001"), BigDecimal.TEN), row(0, 60)),
                latest(), null);
        assertEquals(new BigDecimal("60.001"), result.weight().average());
        assertEquals(new BigDecimal("0.000"), result.weight().previousChange());
    }

    /** 期間内に記録がないとき平均・変化量をゼロに置換しない。 */
    @Test
    void leavesEmptyPeriodUnmeasured() {
        var result = HealthAnalysisCalculator.calculate(AnalysisPeriod.resolve("7", null, null, TODAY),
                List.of(row(8, 66)), latest(), null);
        assertTrue(result.points().isEmpty());
        assertEquals(0, result.registrationRate().signum());
        assertNull(result.weight().average());
        assertNull(result.bmi().change());
        assertNull(result.bmi().previousChange());
    }

    /**
     * 増量・減量・逆方向・超過と基準不明時の目標表示を確認する。
     *
     * @param baseline
     *     設定時の体重
     * @param target
     *     目標体重
     * @param percent
     *     期待する達成率
     * @param achieved
     *     目標到達の有無
     */
    @ParameterizedTest
    @CsvSource({ "55,65,50.0,false", "65,55,50.0,false", "58,59,100,true", "65,61,100,true",
            "61,62,0,false", "60,60,,true", ",62,,false", ",60,,true" })
    void measuresProgress(BigDecimal baseline, BigDecimal target, BigDecimal percent, boolean achieved) {
        var goal = new UserHealthGoal();
        goal.setBaselineWeight(baseline);
        goal.setWeight(target);
        var period = new AnalysisPeriod(TODAY, TODAY);
        var result = HealthAnalysisCalculator.calculate(period, List.of(row(0, 60)), latest(), goal);
        assertEquals(achieved, result.achieved());
        if (percent == null) {
            assertNull(result.progress());
        } else {
            assertEquals(0, percent.compareTo(result.progress()));
        }
        assertNull(result.weeklyChange());
        assertNull(result.monthlyChange());
        assertNull(result.weight().change());
        assertNull(result.weight().previousChange());
        assertEquals(target.subtract(BigDecimal.valueOf(60)), result.points().getFirst().difference());
    }

    /**
     * 欠測日の影響を確認する日次値を返す。
     *
     * @param daysAgo
     *     経過日数
     * @param weight
     *     体重
     * @return 検証用日次値
     */
    private DailyMeasurement row(int daysAgo, int weight) {
        return new DailyMeasurement(TODAY.minusDays(daysAgo), BigDecimal.valueOf(weight),
                BigDecimal.valueOf(weight - 40));
    }

    /**
     * 比較の基点を返す。
     *
     * @return 最新記録
     */
    private HealthInfo latest() {
        var latest = new HealthInfo();
        latest.setWeight(BigDecimal.valueOf(60));
        latest.setHealthInfoRegDate(TODAY.atStartOfDay());
        return latest;
    }
}
