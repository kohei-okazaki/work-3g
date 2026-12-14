package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import jp.co.ha.common.type.Charset;
import jp.co.ha.common.util.StringUtil.PaddingType;

/**
 * 文字列の空判定、バイト境界、カナ変換を検証する。
 *
 * @version 1.0.0
 */
public class StringUtilBoundaryTest {

    /**
     * 未入力は分割・切り出しを行わず、カナ変換では元の値を保つ。
     *
     * @param value
     *     未入力値
     */
    @ParameterizedTest
    @NullAndEmptySource
    void preservesAbsentValues(String value) {
        assertTrue(StringUtil.isBrank(value));
        assertFalse(StringUtil.hasValue(value));
        assertNull(StringUtil.toStrList(value, ","));
        assertNull(StringUtil.slice(value, Charset.UTF_8, 1));
        assertEquals(value, StringUtil.toFullKana(value));
        assertEquals(value, StringUtil.trimFullAndHalfSpace(value));
    }

    /** 空白を除去する判定と空文字だけを扱う判定を区別する。 */
    @Test
    void filtersWhitespace() {
        assertFalse(StringUtil.isBrank(" \t"));
        assertTrue(StringUtil.isEmpty(" \t"));
        assertTrue(StringUtil.hasValue("　"));
        assertEquals("AB", StringUtil.trimFullAndHalfSpace(" A　\tB "));
        assertNull(StringUtil.join(" ", null, "A"));
        assertNull(StringUtil.join(",", null));
        assertEquals("A,,B", StringUtil.join(",", null, "A", "", "B"));
        assertEquals("A,B", StringUtil.join(",", StringUtil::isEmpty, "A", null, " ", "B"));
    }

    /**
     * UTF-8の複数バイト文字の途中では直前の文字までを返す。
     *
     * @param bytes
     *     上限バイト数
     * @param expected
     *     切り出し結果
     */
    @ParameterizedTest
    @CsvSource({ "1,A", "2,A", "3,A", "4,A日", "5,A日B", "6,A日B" })
    void slicesWholeCharacters(int bytes, String expected) {
        assertEquals(expected, StringUtil.slice("A日B", Charset.UTF_8, bytes));
    }

    /**
     * 濁点、半濁点と合成できない記号が混在しても順序を維持する。
     *
     * @param input
     *     変換元
     * @param expected
     *     変換結果
     */
    @ParameterizedTest
    @CsvSource({ "ｶﾞｷﾞｸﾞｹﾞｺﾞ,ガギグゲゴ", "ｻﾞｼﾞｽﾞｾﾞｿﾞ,ザジズゼゾ", "ﾀﾞﾁﾞﾂﾞﾃﾞﾄﾞ,ダヂヅデド",
            "ﾊﾞﾋﾞﾌﾞﾍﾞﾎﾞ,バビブベボ", "ﾊﾟﾋﾟﾌﾟﾍﾟﾎﾟ,パピプペポ", "｡,。", "ｱﾞｲﾟ,ア゛イ゜", "AｱZ, AアZ",
            "Aｱ,Aア", "Ａ￥,Ａ￥" })
    void convertsKana(String input, String expected) {
        assertEquals(expected, StringUtil.toFullKana(input));
    }

    /** 桁埋めの下限と省略記号を含む最小幅を確認する。 */
    @Test
    void respectsWidths() {
        assertEquals("12", StringUtil.paddingSpace("12", 2, PaddingType.LEFT));
        assertEquals("12", StringUtil.paddingSpace("12", -1, PaddingType.RIGHT));
        assertEquals("1  ", StringUtil.paddingSpace("1", 3, PaddingType.LEFT));
        assertEquals("001", StringUtil.padding("1", 3, "0", PaddingType.RIGHT));
        assertEquals("a...", StringUtil.abbreviate("abcdef", 4));
        assertEquals("...f...", StringUtil.abbreviate("abcdefghijkl", 5, 7));
        assertThrows(IllegalArgumentException.class, () -> StringUtil.abbreviate("abcdef", 3));
        assertEquals("Test", StringUtil.capitalize("test"));
    }
}
