package jp.co.ha.business.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * パスワードの方式識別子、ソルト、入力のバイト境界を検証する。
 *
 * @version 1.0.0
 */
public class PasswordConfigTest {

    /**
     * 同じ入力の保存値が毎回異なり、正しい入力だけが両方に一致することを確認する。
     */
    @Test
    void usesFreshBcryptSaltForEveryWrite() {
        PasswordEncoder encoder = new PasswordConfig().passwordEncoder();
        assertInstanceOf(DelegatingPasswordEncoder.class, encoder);
        String first = encoder.encode("Example12");
        String second = encoder.encode("Example12");
        assertFalse(first.equals(second));
        for (String stored : new String[] { first, second }) {
            assertTrue(stored.startsWith("{bcrypt}$2a$12$"));
            assertTrue(PasswordConfig.isSupportedHash(stored));
            assertTrue(encoder.matches("Example12", stored));
            assertFalse(encoder.matches("Example13", stored));
        }
    }

    /**
     * UTF-8で72バイトちょうどの入力は受け付け、超過した入力を切り捨てて保存しない。
     */
    @Test
    void checksUtf8ByteLengthBeforeBcrypt() {
        PasswordEncoder encoder = new PasswordConfig().passwordEncoder();
        assertFalse(PasswordConfig.isValidInput(null));
        assertFalse(PasswordConfig.isValidInput(""));
        assertTrue(PasswordConfig.isValidInput("a".repeat(71)));
        for (String password : new String[] { "a".repeat(72), "あ".repeat(24) }) {
            assertTrue(PasswordConfig.isValidInput(password));
            assertTrue(encoder.matches(password, encoder.encode(password)));
            assertFalse(PasswordConfig.isValidInput(password + "x"));
            assertThrows(IllegalArgumentException.class, () -> encoder.encode(password + "x"));
        }
    }
}
