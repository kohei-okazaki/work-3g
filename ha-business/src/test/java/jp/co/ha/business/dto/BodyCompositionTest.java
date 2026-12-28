package jp.co.ha.business.dto;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 実測値の精度、欠測、境界と算出結果を検証する。
 *
 * @version 1.0.0
 */
public class BodyCompositionTest {

    /** 筋肉量を除脂肪体重と独立して保持し、丸め後も体重と一致する。 */
    @Test
    void calculatesFatAndLeanMass() {
        var weight = new BigDecimal("60.005");
        var values = new BodyComposition(BigDecimal.TEN, BigDecimal.ONE, null).metrics(weight);
        assertEquals(new BigDecimal("6.001"), values.get("bodyFatMass"));
        assertEquals(new BigDecimal("54.004"), values.get("leanBodyMass"));
        assertEquals(BigDecimal.ONE, values.get("muscleMass"));
        var empty = new BodyComposition(null, null, null);
        assertTrue(empty.validFor(weight));
        assertTrue(empty.metrics(weight).values().stream().allMatch(java.util.Objects::isNull));
    }

    /**
     * ゼロ、負数、桁あふれを各項目で拒否する。
     *
     * @param text
     *     範囲外の値
     */
    @ParameterizedTest
    @ValueSource(strings = { "0", "-0.01", "1.0001", "1000" })
    void rejectsInvalidNumbers(String text) {
        var value = new BigDecimal(text);
        assertFalse(new BodyComposition(value, null, null).validFor(BigDecimal.TEN));
        assertFalse(new BodyComposition(null, value, null).validFor(BigDecimal.TEN));
        assertFalse(new BodyComposition(null, null, value).validFor(BigDecimal.TEN));
    }

    /** 百分率の上限、筋肉量と体重の関係、格納上限を区別する。 */
    @Test
    void checksLimits() {
        var max = new BigDecimal("999.999");
        assertTrue(new BodyComposition(new BigDecimal("99.999"), max, max).validFor(max));
        assertTrue(new BodyComposition(null, null, new BigDecimal("0.001")).validFor(max));
        assertFalse(new BodyComposition(BigDecimal.valueOf(100), null, null).validFor(max));
        assertFalse(new BodyComposition(null, max, null).validFor(BigDecimal.TEN));
    }
}
