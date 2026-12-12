package jp.co.ha.business.config;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 一般ユーザと管理者に共通のパスワード保存方式と、照合前の入力・保存形式の制約を定義する。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
public class PasswordConfig {

    /** 保存値の先頭に付けるSpring Securityの方式識別子 */
    private static final String BCRYPT_ID = "bcrypt";
    /** 照合コストと同時ログイン時のCPU負荷を考慮した強度 */
    private static final int STRENGTH = 12;
    /** BCryptで切り捨てずに処理できるUTF-8の最大バイト数 */
    private static final int MAX_BYTES = 72;
    /** 未対応の識別子や異常な計算コストを照合に渡さず、この構成で発行する形式だけを受け付ける。 */
    private static final Pattern STORED_PASSWORD = Pattern.compile(
            "\\{" + BCRYPT_ID + "}\\$2a\\$" + STRENGTH + "\\$[./A-Za-z0-9]{53}");

    /**
     * 登録・更新と認証の両方に使用するエンコーダーを構成する。
     *
     * @return BCryptだけを扱い、ソルトの生成をSpring Securityに委ねるエンコーダー
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder(BCRYPT_ID,
                Map.of(BCRYPT_ID, new BCryptPasswordEncoder(STRENGTH)));
    }

    /**
     * 入力がUTF-8で欠落や置換なしにBCryptへ渡せる範囲か確認する。
     *
     * @param password
     *     入力されたパスワード
     * @return 空でなくUTF-8で72バイト以内の場合はtrue
     */
    public static boolean isValidInput(String password) {
        return password != null && !password.isEmpty() && password.length() <= MAX_BYTES
                && StandardCharsets.UTF_8.newEncoder().canEncode(password)
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }

    /**
     * 旧形式や破損した保存値を認証および回復確定の前に除外する。
     *
     * @param encoded
     *     DBまたは確認済みの回復セッションに保持した値
     * @return 現行の保存形式であればtrue
     */
    public static boolean isSupportedHash(String encoded) {
        return encoded != null && STORED_PASSWORD.matcher(encoded).matches();
    }
}
