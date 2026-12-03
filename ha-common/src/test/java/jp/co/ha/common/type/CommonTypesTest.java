package jp.co.ha.common.type;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.system.SystemProperties.Environment;

/**
 * 共通の列挙型が設定値と外部表現を解決することを検証する。
 *
 * @version 1.0.0
 */
public class CommonTypesTest {

    /** コード値から各列挙値を取得し、未定義値を区別できることを確認する。 */
    @Test
    void resolvesConfiguredValues() {
        assertEquals(Algorithm.SHA_256, Algorithm.of("SHA-256"));
        assertEquals(Charset.UTF_8, Charset.of("UTF-8"));
        assertEquals(Environment.LOCAL, Environment.of("local"));
        assertNull(Environment.of("production"));
        assertTrue(CommonFlag.of("1").get());
        assertFalse(CommonFlag.of("0").get());
        assertTrue(CommonFlag.TRUE.is("1"));
        assertFalse(CommonFlag.TRUE.is(null));
        assertNull(BaseEnum.of(CommonFlag.class, "true"));
    }
}
