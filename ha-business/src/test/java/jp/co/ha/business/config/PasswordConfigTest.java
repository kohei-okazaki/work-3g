package jp.co.ha.business.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * パスワードの方式識別子、ソルト、新旧形式の入力境界を検証する。
 *
 * @version 1.0.0
 */
public class PasswordConfigTest {

    /**
     * 同じ入力の保存値が毎回異なり、正しい入力だけが両方に一致することを確認する。
     */
    @Test
    void usesFreshPbkdf2SaltForEveryWrite() {
        PasswordEncoder encoder = new PasswordConfig().passwordEncoder();
        assertInstanceOf(DelegatingPasswordEncoder.class, encoder);
        String first = encoder.encode("Example12");
        String second = encoder.encode("Example12");
        assertFalse(first.equals(second));
        for (String stored : new String[] { first, second }) {
            assertTrue(stored.startsWith("{pbkdf2-sha256}"));
            assertTrue(PasswordConfig.isSupportedHash(stored));
            assertTrue(encoder.matches("Example12", stored));
            assertFalse(encoder.matches("Example13", stored));
        }
    }

    /**
     * バイト上限を超える補助文字を含む入力も、最後の1文字まで区別する。
     */
    @Test
    void checksCodePointsAndLegacyByteBoundary() {
        PasswordEncoder encoder = new PasswordConfig().passwordEncoder();
        assertFalse(PasswordConfig.isValidInput(null));
        assertFalse(PasswordConfig.isValidInput(""));
        String prefix = "🌸".repeat(71);
        String password = prefix + "花";
        assertTrue(PasswordConfig.isValidInput(password));
        String stored = encoder.encode(password);
        assertTrue(encoder.matches(password, stored));
        assertFalse(encoder.matches(prefix + "葉", stored));
        assertFalse(PasswordConfig.isValidInput(password + "x"));
        assertThrows(IllegalArgumentException.class, () -> encoder.encode(password + "x"));
        assertFalse(encoder.matches(password + "x", stored));
        assertFalse(encoder.matches(password, "{unknown}value"));
        String legacy = "あ".repeat(24);
        String bcrypt = "{bcrypt}" + new BCryptPasswordEncoder(12).encode(legacy);
        assertTrue(PasswordConfig.isSupportedHash(bcrypt));
        assertTrue(encoder.matches(legacy, bcrypt));
        assertFalse(encoder.matches(legacy + "x", bcrypt));
    }
}
