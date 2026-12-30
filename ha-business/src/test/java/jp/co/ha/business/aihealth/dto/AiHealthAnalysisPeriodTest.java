package jp.co.ha.business.aihealth.dto;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/**
 * 日本時間の受付日・予定日と前期間の境界を検証する。
 *
 * @version 1.0.0
 */
public class AiHealthAnalysisPeriodTest {

    /** 日本時間で3月1日の午前0時 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2024-02-29T15:00:00Z"), ZoneOffset.UTC);

    /** 閏年の月間を暦月へ広げず、手動は受付当日を含む。 */
    @Test
    void usesTokyoDateAndAdjacentWindows() {
        var manual = AiHealthAnalysisPeriod.manual(7, CLOCK);
        assertEquals(LocalDate.of(2024, 2, 24), manual.start());
        assertEquals(LocalDate.of(2024, 3, 1), manual.end());
        assertEquals(LocalDate.of(2024, 2, 17), manual.previousStart());
        assertEquals(LocalDate.of(2024, 2, 23), manual.previousEnd());
        var monthly = AiHealthAnalysisPeriod.scheduled(30, manual.end(), CLOCK);
        assertEquals(LocalDate.of(2024, 1, 31), monthly.start());
        assertEquals(LocalDate.of(2024, 2, 29), monthly.end());
        assertEquals(LocalDate.of(2024, 1, 1), monthly.previousStart());
        assertEquals(LocalDate.of(2024, 1, 30), monthly.previousEnd());
        var retry = AiHealthAnalysisPeriod.scheduled(7, LocalDate.of(2024, 1, 2), CLOCK);
        assertEquals(LocalDate.of(2023, 12, 26), retry.start());
        assertEquals(LocalDate.of(2024, 1, 1), retry.end());
        assertEquals(LocalDate.of(2024, 2, 1), AiHealthAnalysisPeriod.manual(30, CLOCK).start());
    }

    /** 未来の予定日、対象外の日数、前期間が取得可能な日付に収まらない場合は拒否する。 */
    @Test
    void rejectsOutOfRangeDates() {
        assertThrows(IllegalArgumentException.class, () -> AiHealthAnalysisPeriod.manual(31, CLOCK));
        assertThrows(IllegalArgumentException.class,
                () -> AiHealthAnalysisPeriod.scheduled(7, LocalDate.of(2024, 3, 2), CLOCK));
        assertThrows(IllegalArgumentException.class,
                () -> AiHealthAnalysisPeriod.scheduled(30, LocalDate.of(1001, 2, 1), CLOCK));
        assertThrows(IllegalArgumentException.class, () -> AiHealthAnalysisPeriod.scheduled(7, null, CLOCK));
    }
}
