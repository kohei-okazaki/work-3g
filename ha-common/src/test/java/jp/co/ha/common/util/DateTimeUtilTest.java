package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jp.co.ha.common.util.DateTimeUtil.DateFormatType;

/**
 * 日時の変換、比較、日付をまたぐ計算が呼び出し元の期待する境界を守ることを検証する。
 *
 * @version 1.0.0
 */
public class DateTimeUtilTest {

    /**
     * 厳密な書式で存在する閏日を日付と日時に変換し、秒まで保持することを確認する。
     */
    @Test
    void parsesAndFormatsValidLeapDay() {
        LocalDate date = LocalDate.of(2024, 2, 29);
        LocalDateTime dateTime = date.atTime(8, 9, 10);

        assertEquals(date, DateTimeUtil.toLocalDate("2024/02/29", DateFormatType.YYYYMMDD_STRICT));
        assertEquals(dateTime, DateTimeUtil.toLocalDateTime("2024/02/29 08:09:10",
                DateFormatType.YYYYMMDDHHMMSS_STRICT));
        assertEquals("2024/02/29 08:09:10",
                DateTimeUtil.toString(dateTime, DateFormatType.YYYYMMDDHHMMSS));
    }

    /**
     * 日時のフォーマットにミリ秒が含まれることを確認する。
     */
    @Test
    void formatsDateTimeWithMilliseconds() {
        LocalDateTime dateTime = LocalDateTime.of(2024, 2, 29, 8, 9, 10, 123_000_000);

        assertEquals("2024/02/29 08:09:10.123",
                DateTimeUtil.toString(dateTime, DateFormatType.YYYYMMDDHHMMSS_MILLIS));
    }

    /**
     * 存在しない日を翌月や月末へ丸めずに拒否することを確認する。
     *
     * @param invalidDate
     *     暦に存在しない日付の文字列
     */
    @ParameterizedTest
    @ValueSource(strings = { "2023/02/29", "2024/04/31" })
    void rejectsNonexistentDatesInStrictParsing(String invalidDate) {
        assertThrows(DateTimeParseException.class,
                () -> DateTimeUtil.toLocalDate(invalidDate, DateFormatType.YYYYMMDD_STRICT));
        assertThrows(DateTimeParseException.class,
                () -> DateTimeUtil.toLocalDateTime(invalidDate + " 08:09:10",
                        DateFormatType.YYYYMMDDHHMMSS_STRICT));
    }

    /**
     * 文字列または書式が指定されない場合は変換結果が存在しないことを確認する。
     */
    @Test
    void returnsNullWhenInputOrFormatIsMissing() {
        assertAll(
                () -> assertNull(DateTimeUtil.toLocalDate(null, DateFormatType.YYYYMMDD_STRICT)),
                () -> assertNull(DateTimeUtil.toLocalDate("2024/02/29", null)),
                () -> assertNull(DateTimeUtil.toLocalDateTime(null, DateFormatType.YYYYMMDDHHMMSS_STRICT)),
                () -> assertNull(DateTimeUtil.toLocalDateTime("2024/02/29 08:09:10", null)));
    }

    /**
     * 同一日時を比較範囲に含めるフラグと、区間の両端を除く判定を確認する。
     */
    @Test
    void distinguishesInclusiveComparisonFromAnOpenInterval() {
        LocalDateTime start = LocalDateTime.of(2024, 12, 31, 23, 0);
        LocalDateTime end = LocalDateTime.of(2025, 1, 1, 0, 0);
        LocalDateTime inside = start.plusMinutes(30);

        assertAll(
                () -> assertTrue(DateTimeUtil.isAfter(start, start, true)),
                () -> assertFalse(DateTimeUtil.isAfter(start, start, false)),
                () -> assertTrue(DateTimeUtil.isBefore(end, end, true)),
                () -> assertFalse(DateTimeUtil.isBefore(end, end, false)),
                () -> assertTrue(DateTimeUtil.isBetWeen(start, inside, end)),
                () -> assertFalse(DateTimeUtil.isBetWeen(start, start, end)),
                () -> assertFalse(DateTimeUtil.isBetWeen(start, end, end)));
    }

    /**
     * 月末と閏日に対する加減算が、移動先の暦に存在する日を返すことを確認する。
     */
    @Test
    void adjustsMonthAndYearArithmeticAtTheEndOfFebruary() {
        LocalDate leapDay = LocalDate.of(2024, 2, 29);

        assertAll(
                () -> assertEquals(leapDay, DateTimeUtil.addMonth(LocalDate.of(2024, 1, 31), 1)),
                () -> assertEquals(leapDay, DateTimeUtil.minusMonth(LocalDate.of(2024, 3, 31), 1)),
                () -> assertEquals(LocalDate.of(2025, 2, 28), DateTimeUtil.addYear(leapDay, 1)),
                () -> assertEquals(LocalDate.of(2023, 2, 28), DateTimeUtil.minusYear(leapDay, 1)));
    }

    /**
     * Date型との往復で、日付とミリ秒精度の日時が保持されることを確認する。
     */
    @Test
    void roundTripsCalendarValuesThroughLegacyDate() {
        LocalDate date = LocalDate.of(2024, 2, 29);
        LocalDateTime dateTime = date.atTime(12, 34, 56, 123_000_000);

        assertEquals(date, DateTimeUtil.toLocalDate(DateTimeUtil.toDate(date)));
        assertEquals(dateTime, DateTimeUtil.toLocalDateTime(DateTimeUtil.toDate(dateTime)));
    }

    /**
     * 分単位の時刻差は秒の端数を切り捨て、逆順では負の値を返すことを確認する。
     */
    @Test
    void returnsSignedWholeMinutesBetweenTimes() {
        LocalTime start = LocalTime.of(8, 0, 30);
        LocalTime end = LocalTime.of(9, 5, 29);

        assertEquals(64, DateTimeUtil.diffLocalTimeByMinute(start, end));
        assertEquals(-64, DateTimeUtil.diffLocalTimeByMinute(end, start));
    }
}
