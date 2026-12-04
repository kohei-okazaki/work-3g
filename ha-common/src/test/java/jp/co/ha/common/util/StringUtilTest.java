package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.BaseCommonTest;
import jp.co.ha.common.type.Charset;
import jp.co.ha.common.util.StringUtil.PaddingType;

/**
 * {@linkplain StringUtil} のjUnit
 *
 * @version 1.0.0
 */
public class StringUtilTest extends BaseCommonTest {

    /**
     * 区切り文字を基準に文字列の要素を取り出せることを確認する。
     *
     * @see StringUtil#toStrList
     */
    @Test
    public void toStrListTest() {
        {
            String str = "1,2,3,4";
            List<String> resultList = StringUtil.toStrList(str, StringUtil.COMMA);
            List<String> list = Arrays.asList("1", "2", "3", "4");
            for (int i = 0; i < list.size(); i++) {
                assertEquals(resultList.get(i), list.get(i));
            }
        }
        {
            String str = "1,2,3,4";
            List<String> resultList = StringUtil.toStrList(str, StringUtil.COMMA);
            List<String> list = Arrays.asList("1", "2", "3", "3");
            assertEquals(resultList.getFirst(), list.getFirst());
            assertEquals(resultList.get(1), list.get(1));
            assertEquals(resultList.get(2), list.get(2));
            assertNotEquals(resultList.get(3), list.get(3));
        }
    }

    /**
     * 値が空かどうかの判定を確認する。
     *
     * @see StringUtil#isEmpty
     */
    @Test
    public void isEmptyTest() {
        {
            String str = null;
            assertTrue(StringUtil.isEmpty(str));
        }
        {
            String str = "";
            assertTrue(StringUtil.isEmpty(str));
        }
        {
            String str = "  ";
            assertTrue(StringUtil.isEmpty(str));
        }
        {
            String str = "a";
            assertFalse(StringUtil.isEmpty(str));
        }
    }

    /**
     * 空白だけで構成された文字列の判定を確認する。
     *
     * @see StringUtil#isBrank
     */
    @Test
    public void isBrankTest() {
        {
            String str = null;
            assertTrue(StringUtil.isBrank(str));
        }
        {
            String str = "";
            assertTrue(StringUtil.isBrank(str));
        }
        {
            String str = "  ";
            assertFalse(StringUtil.isBrank(str));
        }
        {
            String str = "a";
            assertFalse(StringUtil.isBrank(str));
        }
    }

    /**
     * 文字列に有効な値があるかどうかの判定を確認する。
     *
     * @see StringUtil#hasValue
     */
    @Test
    public void hasValueTest() {
        {
            String str = "";
            assertFalse(StringUtil.hasValue(str));
        }
        {
            String str = null;
            assertFalse(StringUtil.hasValue(str));
        }
        {
            String str = "a";
            assertTrue(StringUtil.hasValue(str));
        }
    }

    /**
     * 半角空白を補い、指定した方向に文字列を揃えることを確認する。
     *
     * @see StringUtil#paddingSpace
     */
    @Test
    public void paddingSpaceTest() {
        {
            String target = "";
            int length = 5;
            PaddingType paddingType = PaddingType.LEFT;
            assertEquals(StringUtil.paddingSpace(target, length, paddingType),
                    "     ");
        }
        {
            String target = "";
            int length = 5;
            PaddingType paddingType = PaddingType.LEFT;
            assertNotEquals(StringUtil.paddingSpace(target, length, paddingType),
                    " ");
        }
        {
            String target = "a";
            int length = 5;
            PaddingType paddingType = PaddingType.LEFT;
            assertEquals(StringUtil.paddingSpace(target, length, paddingType),
                    "a    ");
        }
        {
            String target = "a";
            int length = 5;
            PaddingType paddingType = PaddingType.RIGHT;
            assertEquals(StringUtil.paddingSpace(target, length, paddingType),
                    "    a");
        }
        {
            String target = "12345";
            int length = 1;
            PaddingType paddingType = PaddingType.LEFT;
            assertEquals(StringUtil.paddingSpace(target, length, paddingType),
                    "12345");
        }
        {
            String target = "12345";
            int length = 1;
            PaddingType paddingType = PaddingType.RIGHT;
            assertEquals(StringUtil.paddingSpace(target, length, paddingType),
                    "12345");
        }

    }

    /**
     * 指定のバイト数で切り詰める際、複数バイト文字を途中で切断しないことを確認する。
     *
     * @see StringUtil#slice
     */
    @Test
    public void testSlice() {
        {
            String str = "あいうえお";
            Charset charset = Charset.SHIFT_JIS;
            int length = 4;
            assertEquals("あい", StringUtil.slice(str, charset, length));
        }
        {
            String str = "あいうえお";
            Charset charset = Charset.SHIFT_JIS;
            int length = 5;
            assertEquals("あい", StringUtil.slice(str, charset, length));
        }
        {
            String str = "";
            Charset charset = Charset.SHIFT_JIS;
            int length = 4;
            assertEquals(null, StringUtil.slice(str, charset, length));
        }
        {
            String str = null;
            Charset charset = Charset.SHIFT_JIS;
            int length = 5;
            assertEquals(null, StringUtil.slice(str, charset, length));
        }

        {
            String str = "あいうえお";
            Charset charset = Charset.UTF_8;
            int length = 4;
            assertEquals("あ", StringUtil.slice(str, charset, length));
        }
        {
            String str = "あいうえお";
            Charset charset = Charset.UTF_8;
            int length = 5;
            assertEquals("あ", StringUtil.slice(str, charset, length));
        }
        {
            String str = "あいうえお";
            Charset charset = Charset.UTF_8;
            int length = 6;
            assertEquals("あい", StringUtil.slice(str, charset, length));
        }
        {
            String str = "あいうえお";
            Charset charset = Charset.UTF_8;
            int length = 7;
            assertEquals("あい", StringUtil.slice(str, charset, length));
        }
    }

    /**
     * 文字列の前後にある全角と半角の空白が取り除かれることを確認する。
     *
     * @see StringUtil#trimFullAndHalfSpace
     */
    @Test
    public void testTrimFullAndHalfSpace() {
        {
            String value = null;
            assertEquals(null, StringUtil.trimFullAndHalfSpace(value));
        }
        {
            String value = "";
            assertEquals("", StringUtil.trimFullAndHalfSpace(value));
        }
        {
            String value = null;
            assertEquals(null, StringUtil.trimFullAndHalfSpace(value));
        }
        {
            String value = " 　";
            assertEquals("", StringUtil.trimFullAndHalfSpace(value));
        }
        {
            String value = " 　A 　B 　";
            assertEquals("AB", StringUtil.trimFullAndHalfSpace(value));
        }
    }

    /**
     * 半角カナを全角カナに変換できることを確認する。
     *
     * @see StringUtil#toFullKana
     */
    @Test
    public void testToFullKana() {
        {
            String str = null;
            assertEquals(null, StringUtil.toFullKana(str));
        }
        {
            String str = "";
            assertEquals("", StringUtil.toFullKana(str));
        }
        {
            String str = "ｱｲ";
            assertEquals("アイ", StringUtil.toFullKana(str));
        }
        {
            String str = "ガｶﾞガ";
            assertEquals("ガガガ", StringUtil.toFullKana(str));
        }
        {
            String str = "ガﾊﾞﾊﾟガ";
            assertEquals("ガバパガ", StringUtil.toFullKana(str));
        }
    }

    /**
     * 表示文字数を超える文字列を省略できることを確認する。
     *
     * @see StringUtil#abbreviate
     */
    @Test
    public void testAbbreviate() {
        {
            String str = null;
            int maxWidth = 4;
            assertEquals(null, StringUtil.abbreviate(str, maxWidth));
        }
        {
            String str = "";
            int maxWidth = 4;
            assertEquals("", StringUtil.abbreviate(str, maxWidth));
        }
        {
            String str = "abcd";
            int maxWidth = 4;
            assertEquals("abcd", StringUtil.abbreviate(str, maxWidth));
        }
        {
            String str = "abcdefghi";
            int maxWidth = 4;
            assertEquals("a...", StringUtil.abbreviate(str, maxWidth));
        }
    }

}
