package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Date;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.BaseCommonTest;
import jp.co.ha.common.util.DateUtil.DateFormatType;

/**
 * {@linkplain DateUtil} のjUnit
 *
 * @version 1.0.0
 */
@SuppressWarnings({ "javadoc", "deprecation" })
public class DateUtilTest extends BaseCommonTest {

    /**
     * 区切り記号のない年月が日付として認識されることを確認する。
     */
    @Test
    public void test() {
        String yyyymm = "202009";
        DateTimeUtil.DateFormatType type = DateTimeUtil.DateFormatType.YYYYMM_NOSEP;
        assertTrue(DateTimeUtil.isDate(yyyymm, type));
    }

    /**
     * 指定の文字列が日付に変換され、解釈できない場合は{@code null}が返ることを確認する。
     *
     * @see DateUtil#toDate
     */
    @Test
    public void toDateTest() {
        {
            Date date = DateUtil.toDate("hoge");
            assertEquals(null, date);
        }
        {
            Date date1 = DateUtil.toDate("2000/01/01 12:34:56");
            Date date2 = DateUtil.toDate("2000/01/01 12:34:56");
            assertEquals(date1, date2);
        }
        {
            Date date1 = DateUtil.toDate("2000/01/01 12:34:56");
            Date date2 = DateUtil.toDate("2000/01/01 12:34:57");
            assertNotEquals(date1, date2);
        }
    }

    /**
     * 比較対象の日付が基準日より前かどうかを判定できることを確認する。
     *
     * @see DateUtil#isBefore
     */
    @Test
    public void isBeforeTest() {
        {
            Date before = DateUtil.toDate("2000/01/01 12:34:56");
            Date after = DateUtil.toDate("2000/01/01 12:34:57");
            assertTrue(DateUtil.isBefore(before, after, false));
        }
        {
            Date before = DateUtil.toDate("2000/01/01 12:34:56");
            Date after = DateUtil.toDate("2000/01/01 12:34:56");
            assertFalse(DateUtil.isBefore(before, after, false));
        }
        {
            Date before = DateUtil.toDate("2000/01/01 12:34:57");
            Date after = DateUtil.toDate("2000/01/01 12:34:56");
            assertFalse(DateUtil.isBefore(before, after, false));
        }
    }

    /**
     * 比較対象の日付が基準日より後かどうかを判定できることを確認する。
     *
     * @see DateUtil#isAfter
     */
    @Test
    public void isAfterTest() {
        {
            Date before = DateUtil.toDate("2000/01/01 12:34:56");
            Date after = DateUtil.toDate("2000/01/01 12:34:57");
            assertEquals(DateUtil.isAfter(before, after, false), false);
        }
        {
            Date before = DateUtil.toDate("2000/01/01 12:34:56");
            Date after = DateUtil.toDate("2000/01/01 12:34:56");
            assertEquals(DateUtil.isAfter(before, after, true), true);
        }
        {
            Date before = DateUtil.toDate("2000/01/01 12:34:57");
            Date after = DateUtil.toDate("2000/01/01 12:34:56");
            assertEquals(DateUtil.isAfter(before, after, false), true);
        }
    }

    /**
     * 指定された日付の一致を判定できることを確認する。
     *
     * @see DateUtil#isSameDate
     */
    @Test
    public void isSameDateTest() {
        {
            Date before = DateUtil.toDate("2000/01/01 12:34:56");
            Date after = DateUtil.toDate("2000/01/01 12:34:56");
            assertEquals(DateUtil.isSameDate(before, after), true);
        }
        {
            Date before = DateUtil.toDate("2000/01/01 12:34:56");
            Date after = DateUtil.toDate("2000/01/01 12:34:57");
            assertEquals(DateUtil.isSameDate(before, after), false);
        }
    }

    /**
     * 基準となる日付の範囲に指定の日付が含まれるかを確認する。
     *
     * @see DateUtil#isBetWeenDate
     */
    @Test
    public void isBetWeenDateTest() {
        {
            Date startDate = DateUtil.toDate("2000/01/01 12:34:55");
            Date target = DateUtil.toDate("2000/01/01 12:34:56");
            Date endDate = DateUtil.toDate("2000/01/01 12:34:57");
            assertEquals(DateUtil.isBetWeenDate(startDate, target, endDate), true);
        }
        {
            Date startDate = DateUtil.toDate("2000/01/01 12:34:55");
            Date target = DateUtil.toDate("2000/01/01 12:34:56");
            Date endDate = DateUtil.toDate("2000/01/01 12:34:57");
            assertEquals(DateUtil.isBetWeenDate(endDate, target, startDate), false);
        }

    }

    /**
     * 時刻をその日の開始時刻に揃えられることを確認する。
     *
     * @see DateUtil#toStartDate
     */
    @Test
    public void toStartDateTest() {
        {
            Date date1 = DateUtil.toDate("2000/01/01 00:00:00");
            Date date2 = DateUtil.toStartDate(DateUtil.toDate("2000/01/01 12:34:56"));
            assertEquals(date1, date2);
        }
    }

    /**
     * 時刻をその日の終了時刻に揃えられることを確認する。
     *
     * @see DateUtil#toEndDate
     */
    @Test
    public void toEndDateTest() {
        {
            Date date1 = DateUtil.toDate("2000/01/01 23:59:59");
            Date date2 = DateUtil.toEndDate(DateUtil.toDate("2000/01/01 12:34:56"));
            assertEquals(date1, date2);
        }
    }

    /**
     * 書式に適合する日付文字列を検出できることを確認する。
     *
     * @see DateUtil#isDate(String, DateFormatType)
     */
    @Test
    public void testIsDate() {
        {
            String date = "2020101";
            assertFalse(DateUtil.isDate(date, DateFormatType.YYYYMM_NOSEP), "日付形式の想定です");
        }
        {
            String date = "202009";
            assertTrue(DateUtil.isDate(date, DateFormatType.YYYYMM_NOSEP), "日付形式の想定です");
        }
        {
            String date = "2020/09";
            assertTrue(DateUtil.isDate(date, DateFormatType.YYYYMM), "日付形式の想定です");
        }
        {
            String date = "2020/09/01";
            assertTrue(DateUtil.isDate(date, DateFormatType.YYYYMMDD), "日付形式の想定です");
        }
    }
}
