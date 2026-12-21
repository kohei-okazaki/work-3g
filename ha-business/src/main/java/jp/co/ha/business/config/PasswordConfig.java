package jp.co.ha.business.config;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm;

import jp.co.ha.common.validator.PasswordPolicy;

/**
 * 一般ユーザと管理者に共通のパスワード保存方式と、照合前の入力・保存形式の制約を定義する。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
public class PasswordConfig {

    /** 期限を明示しない新規登録で使用するMySQL DATEの最大値 */
    public static final LocalDate NO_EXPIRY = LocalDate.of(9999, 12, 31);
    /** 反復回数とソルト長を含む保存仕様の識別子 */
    private static final String ID = "pbkdf2-sha256";
    /** 16バイトのソルトと32バイトの導出鍵を16進形式で保存する。 */
    private static final Pattern CURRENT = Pattern.compile("\\{" + ID + "}[0-9a-f]{96}");
    /** 従来発行したBCryptの版と強度だけを許可する。 */
    private static final Pattern LEGACY = Pattern.compile("\\{bcrypt}\\$2a\\$12\\$[./A-Za-z0-9]{53}");

    /**
     * 新規保存にはPBKDF2を使い、従来のBCryptは照合だけに使用する。
     *
     * @return 保存方式を識別して照合するエンコーダー
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        var pbkdf2 = new Pbkdf2PasswordEncoder("", 16, 600_000,
                SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
        return new DelegatingPasswordEncoder(ID, Map.of(ID, pbkdf2, "bcrypt", new BCryptPasswordEncoder(12))) {
            @Override
            protected String encodeNonNullPassword(String rawPassword) {
                if (!isValidInput(rawPassword)) {
                    throw new IllegalArgumentException("パスワードの入力形式が不正です");
                }
                return super.encodeNonNullPassword(rawPassword);
            }

            @Override
            protected boolean matchesNonNull(String rawPassword, String encodedPassword) {
                if (!canMatch(rawPassword, encodedPassword)) {
                    return false;
                }
                return super.matchesNonNull(rawPassword, encodedPassword);
            }
        };
    }

    /**
     * 入力と保存形式の組み合わせが実際の照合処理に進めるかを判定する。
     *
     * @param raw
     *     入力パスワード
     * @param encoded
     *     保存済みのパスワード
     * @return 保存方式の長さ制約を含めて照合できる場合はtrue
     */
    public static boolean canMatch(String raw, String encoded) {
        return isValidInput(raw) && isSupportedHash(encoded)
                && (!encoded.startsWith("{bcrypt}") || raw.getBytes(StandardCharsets.UTF_8).length <= 72);
    }

    /**
     * 既存の短い認証情報も照合できるよう入力上限と文字表現を確認する。
     *
     * @param password
     *     入力値
     * @return 照合できる入力の場合はtrue
     */
    public static boolean isValidInput(String password) {
        return PasswordPolicy.canVerify(password);
    }

    /**
     * 照合対象を発行済みの保存仕様に限定する。
     *
     * @param encoded
     *     DBの保存値
     * @return 対応する保存形式であればtrue
     */
    public static boolean isSupportedHash(String encoded) {
        return isCurrentHash(encoded) || encoded != null && LEGACY.matcher(encoded).matches();
    }

    /**
     * 確認画面からの確定に使用できる保存形式か判定する。
     *
     * @param encoded
     *     確認済みの保存値
     * @return 新規発行形式であればtrue
     */
    public static boolean isCurrentHash(String encoded) {
        return encoded != null && CURRENT.matcher(encoded).matches();
    }
}
