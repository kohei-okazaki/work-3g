package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import jp.co.ha.common.util.DateTimeUtil.DateFormatType;
import jp.co.ha.common.util.DateTimeUtil.ZoneIdType;

/**
 * 固定日時で暦の境界と時刻比較を検証する。
 *
 * @version 1.0.0
 */
public class DateTimeUtilBoundaryTest {

    /** 東京で年が変わる瞬間とシステム標準時での変換を確認する。 */
    @Test
    void crossesYearInTokyo() {
        var instant = Instant.parse("2024-12-31T15:00:00Z");
        var tokyo = ZoneIdType.of("Asia/Tokyo").getZoneId();
        var midnight = LocalDateTime.ofInstant(instant, tokyo);
        var newYear = LocalDate.of(2025, 1, 1);
        assertEquals(DateTimeUtil.toLocalDateTime(newYear), midnight);
        assertEquals(instant, DateTimeUtil.toDate(LocalDateTime.ofInstant(instant, ZoneId.systemDefault())).toInstant());
        assertEquals(newYear, DateTimeUtil.addDay(LocalDate.of(2024, 12, 31), 1));
        assertEquals(LocalDate.of(2024, 12, 31), DateTimeUtil.minusDay(newYear, 1));
        assertEquals(LocalDate.of(2024, 12, 25), DateTimeUtil.minusWeek(newYear, 1));
        assertEquals(newYear, DateTimeUtil.addWeek(LocalDate.of(2024, 12, 25), 1));
        assertEquals(31, DateTimeUtil.getLastDayOfMonth(midnight));
    }

    /**
     * 世紀年を含めて月初から月末までの日付が連続する。
     *
     * @param year
     *     対象年
     * @param days
     *     二月の日数
     */
    @ParameterizedTest
    @CsvSource({ "1900,28", "2000,29", "2024,29", "2100,28" })
    void buildsFebruary(int year, int days) {
        var first = LocalDate.of(year, 2, 1);
        var last = LocalDate.of(year, 2, days);
        assertEquals(first.datesUntil(last.plusDays(1)).toList(), DateTimeUtil.getLocalDateList(first.plusDays(10)));
        var noon = last.atTime(LocalTime.NOON);
        assertEquals(last.atStartOfDay(), DateTimeUtil.getStartDay(noon));
        assertEquals(last.atStartOfDay(), DateTimeUtil.getStartDay(last));
        assertEquals(last.atTime(23, 59, 59), DateTimeUtil.getEndDay(noon));
        assertEquals(last.atTime(23, 59, 59), DateTimeUtil.getEndDay(last));
    }

    /**
     * 日付、時刻、日時の同値を含む場合と含まない場合を比較する。
     *
     * @param inclusive
     *     同値を含める場合はtrue
     */
    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void comparesEndpoints(boolean inclusive) {
        var date = LocalDate.of(2024, 2, 29);
        var time = LocalTime.NOON;
        var timestamp = date.atTime(time);
        assertEquals(inclusive, DateTimeUtil.isBefore(date, date, inclusive));
        assertEquals(inclusive, DateTimeUtil.isAfter(date, date, inclusive));
        assertEquals(inclusive, DateTimeUtil.isAfter(time, time, inclusive));
        assertTrue(DateTimeUtil.isAfter(time, time.minusNanos(1), inclusive));
        assertTrue(DateTimeUtil.isBefore(date, date.plusDays(1), inclusive));
        assertTrue(DateTimeUtil.isAfter(date, date.minusDays(1), inclusive));
        assertTrue(DateTimeUtil.isBefore(timestamp, timestamp.plusNanos(1), inclusive));
        assertTrue(DateTimeUtil.isAfter(timestamp, timestamp.minusNanos(1), inclusive));
    }

    /** 厳密な日時変換で翌日への繰り上がりを許可しない。 */
    @Test
    void rejectsInvalidMidnight() {
        var format = DateFormatType.of("uuuuMMddHHmmss");
        assertThrows(DateTimeParseException.class, () -> DateTimeUtil.toLocalDateTime("20241231240000", format));
        var lastSecond = DateTimeUtil.toLocalDateTime("20241231235959", format);
        assertEquals("2024/12/31 23:59:59.000",
                DateTimeUtil.toString(lastSecond, DateFormatType.YYYYMMDDHHMMSS_MILLIS));
        assertTrue(DateTimeUtil.isDate("2024/02/29", DateFormatType.YYYYMMDD));
        assertFalse(DateTimeUtil.isDate("2023/02/29", DateFormatType.YYYYMMDD));
    }
}
