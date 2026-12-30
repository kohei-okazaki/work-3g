package jp.co.ha.business.workout.calculator;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import jp.co.ha.business.workout.dto.WorkoutAnalysis.Totals;
import jp.co.ha.business.workout.dto.WorkoutTotals;
import jp.co.ha.db.dto.DailyMeasurement;
import jp.co.ha.db.dto.WorkoutLine;

/**
 * 外部重量の負荷量と Epley 式の適用境界を検証する。
 *
 * @version 1.0.0
 */
public class WorkoutCalculatorTest {

    /** 週・月・年の境界で、同じ実績の時間や対象部位を重複させない。 */
    @Test
    void separatesEquipmentPeriodsSessionsAndMissingValues() {
        var sunday = LocalDate.of(2025, 12, 28);
        var monday = sunday.plusDays(1);
        var january = LocalDate.of(2026, 1, 1);
        var rows = List.of(
                new WorkoutLine(1L, sunday, null, 1, 1L, "ベンチ", "胸", "WEIGHTED", 20, null, null, null, null,
                        1, new BigDecimal("60"), 5, 30, sunday.atStartOfDay()),
                new WorkoutLine(1L, sunday, null, 1, 1L, "ベンチ", "胸", "WEIGHTED", 20, null, null, null, null,
                        2, new BigDecimal("50"), 8, 30, sunday.atStartOfDay()),
                new WorkoutLine(1L, sunday, null, 2, 2L, "腕立て", "胸", "BODYWEIGHT", 10, null, null, null, null,
                        1, null, 12, 0, sunday.atStartOfDay()),
                new WorkoutLine(2L, monday, null, 1, 11L, "歩行", null, "STEPS", 15, null, 2000, null, null,
                        null, null, null, null, monday.atStartOfDay()),
                new WorkoutLine(3L, january, null, 1, 3L, "スクワット", "脚", "WEIGHTED", 25, null, null, null, null,
                        1, new BigDecimal("100"), 11, null, january.atStartOfDay()));
        var measurement = new DailyMeasurement(monday, new BigDecimal("55.123"), BigDecimal.TEN, null,
                new BigDecimal("30"));
        var report = WorkoutCalculator.analyze(sunday, january, rows, List.of(measurement));
        assertTrue(report.hasWorkouts());
        assertEquals(new WorkoutTotals(3, 70, 2, 4, 36, new BigDecimal("100.00"), new BigDecimal("1800.00")),
                WorkoutCalculator.summarize(rows));
        assertEquals(new WorkoutTotals(1, 10, 1, 1, 12, null, null),
                WorkoutCalculator.summarize(List.of(rows.get(2))));
        assertNull(WorkoutCalculator.summarize(List.of()));
        assertEquals(new Totals(30, 1), report.weekly().get(sunday.minusDays(6)));
        assertEquals(new Totals(40, 1), report.weekly().get(monday));
        assertEquals(new Totals(45, 1), report.monthly().get(sunday.withDayOfMonth(1)));
        assertEquals(new Totals(25, 1), report.monthly().get(january));
        assertEquals(Map.of("胸", 1, "脚", 1), report.byPart());
        assertEquals(3, report.strength().size());
        var bench = report.strength().getFirst();
        assertEquals(bench.summary(), bench.daily().get(sunday));
        assertEquals(new BigDecimal("60"), bench.summary().weight());
        assertEquals(8, bench.summary().repetitions());
        assertEquals(new BigDecimal("700"), bench.summary().volume());
        assertEquals(new BigDecimal("70.0"), bench.summary().estimate());
        assertNull(report.strength().get(1).summary().volume());
        assertNull(report.strength().getLast().summary().estimate());
        assertEquals(List.of(measurement), report.measurements());
        var empty = WorkoutCalculator.analyze(monday, monday, List.of(), List.of());
        assertFalse(empty.hasWorkouts());
        assertEquals(new Totals(0, 0), empty.weekly().get(monday));
        assertTrue(empty.strength().isEmpty());
    }

    /** 1 回や高回数を推定せず、自重は重量系指標に含めない。 */
    @Test
    void estimatesOnlyWeightedSets() {
        var weight = new BigDecimal("60.00");
        assertNull(WorkoutCalculator.estimate(null, 8));
        assertNull(WorkoutCalculator.estimate(weight, 1));
        assertEquals(new BigDecimal("64.0"), WorkoutCalculator.estimate(weight, 2));
        assertEquals(new BigDecimal("80.0"), WorkoutCalculator.estimate(weight, 10));
        assertNull(WorkoutCalculator.estimate(weight, 11));
    }
}
