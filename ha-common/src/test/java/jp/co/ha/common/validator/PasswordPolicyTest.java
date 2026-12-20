package jp.co.ha.common.validator;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.validation.Validation;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.validator.annotation.Password;

/**
 * 一般利用者と管理者の全経路に共通するパスワード条件の境界を検証する。
 *
 * @version 1.0.0
 */
public class PasswordPolicyTest {

    /** 新規設定と本人確認で適用する制約を分ける。 */
    @Test
    void appliesTheBlocklistOnlyWhenSettingAPassword() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            for (String example : new String[] { "1qaz2wsx3edc4rfv", " 1QAZ2WSX3EDC4RFV ", "old" }) {
                assertEquals(1, validator.validateValue(Fields.class, "password", example).size());
                assertTrue(validator.validateValue(Fields.class, "current", example).isEmpty());
            }
            assertTrue(validator.validateValue(Fields.class, "password", "example 日本語 password").isEmpty());
            assertTrue(validator.validateValue(Fields.class, "password", null).isEmpty());
            assertTrue(validator.validateValue(Fields.class, "current", " ").isEmpty());
            assertEquals(1, validator.validateValue(Fields.class, "current", "a".repeat(73)).size());
        }
    }

    /**
     * 用途別の制約だけを検証するフォーム。
     *
     * @version 1.0.0
     */
    public static class Fields {
        /** 新規設定用 */
        @Password
        public String password;
        /** 本人確認用 */
        @Password(current = true)
        public String current;
    }

    /** 補助文字は1文字、前後の空白も入力の一部として扱う。 */
    @Test
    void countsUnicodeCodePoints() {
        assertFalse(PasswordPolicy.accepts("🌸".repeat(13) + "末"));
        for (int length : new int[] { 15, 16, 64, 71, 72 }) {
            assertTrue(PasswordPolicy.accepts("🌸".repeat(length - 1) + "末"));
        }
        assertFalse(PasswordPolicy.accepts("🌸".repeat(72) + "末"));
        assertTrue(PasswordPolicy.accepts(" 山と海を眺める 日曜日の朝！ "));
        assertTrue(PasswordPolicy.canVerify("短い"));
    }

    /** 既存のパスワードを設定経路から再登録する場合も強度検査を省略しない。 */
    @Test
    void rejectsPredictableAndMalformedPasswords() {
        assertFalse(PasswordPolicy.accepts(null));
        for (String invalid : new String[] { "", " ".repeat(20), "123456789012345",
                "abcdefghijklmnopqrstuvwxyz", "Password123456789!", "abc".repeat(6),
                "雪".repeat(16), "example-fixture-\uD800", "example-fixture-\n" }) {
            assertFalse(PasswordPolicy.accepts(invalid));
        }
    }
}
