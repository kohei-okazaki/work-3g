package jp.co.ha.business.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.crypto.password.PasswordEncoder;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.encodeanddecode.Sha256HashEncoder;
import jp.co.ha.db.entity.User;

/**
 * ログイン時の認証判定とアカウント状態ごとのエラーコードを検証する。
 *
 * @version 1.0.0
 */
public class LoginCheckTest {

    /** 本番と同じ登録・照合設定 */
    private PasswordEncoder encoder;
    /** 保存値の受け入れ可否を判定する対象 */
    private LoginCheck loginCheck;

    /**
     * 各テストを独立したエンコーダーで実行する。
     */
    @BeforeEach
    void setUp() {
        encoder = new PasswordConfig().passwordEncoder();
        loginCheck = new LoginCheck(encoder);
    }

    /**
     * アカウントが見つからなければ、存在しないことを示すエラーを返すことを検証する。
     */
    @Test
    void rejectsMissingAccount() {
        LoginCheckResult result = loginCheck.check(Optional.empty(), "input");
        assertTrue(result.hasError());
        assertEquals(DashboardErrorCode.ACCOUNT_EXIST, result.getErrorCode());
    }

    /**
     * ハッシュが一致し、有効なアカウントではログインを許可することを検証する。
     */
    @Test
    void acceptsValidAccountWithMatchingPassword() {
        User account = account(false, LocalDate.of(2999, 1, 1));

        LoginCheckResult result = loginCheck.check(Optional.of(account), "example-password");

        assertFalse(result.hasError());
        assertNull(result.getErrorCode());
    }

    /**
     * 異なる拒否理由に対応したコードを返し、パスワード不一致を先に判定することを検証する。
     *
     * @param password
     *     入力したパスワード
     * @param deleted
     *     アカウントの削除フラグ
     * @param expiryYear
     *     有効期限の年
     * @param expected
     *     拒否理由のエラーコード
     */
    @ParameterizedTest
    @CsvSource({
        "incorrect, true, 2000, ACCOUNT_INVALID_PASSWORD",
        "example-password, true, 2000, ACCOUNT_DELETE",
        "example-password, false, 2000, ACCOUNT_EXPIRED"
    })
    void reportsTheFirstApplicableRejection(String password, boolean deleted, int expiryYear,
            DashboardErrorCode expected) {
        User account = account(deleted, LocalDate.of(expiryYear, 1, 1));

        LoginCheckResult result = loginCheck.check(Optional.of(account), password);

        assertTrue(result.hasError());
        assertEquals(expected, result.getErrorCode());
    }

    /**
     * 旧方式で正しい入力と一致する保存値も認証に利用できないことを確認する。
     *
     * @throws BaseException
     *     旧形式のテストデータを作成できない場合
     */
    @Test
    void rejectsLegacyPassword() throws BaseException {
        var user = account(false, LocalDate.MAX);
        user.setPassword(new Sha256HashEncoder().encode("example-password", user.getMailAddress()));
        var result = loginCheck.check(Optional.of(user), "example-password");
        assertEquals(DashboardErrorCode.ACCOUNT_INVALID_PASSWORD, result.getErrorCode());
    }

    /**
     * 先頭72バイトまで一致する長い入力でも照合に成功しないことを確認する。
     */
    @Test
    void rejectsAnOverlongInputWithAMatchingPrefix() {
        var account = new User();
        String prefix = "あ".repeat(24);
        account.setPassword(encoder.encode(prefix));
        var result = loginCheck.check(Optional.of(account), prefix + "x");
        assertEquals(DashboardErrorCode.ACCOUNT_INVALID_PASSWORD, result.getErrorCode());
    }

    /**
     * 識別子やBCrypt本体が不正な場合も通常の認証エラーとする。
     */
    @Test
    void rejectsUnsupportedValues() {
        var account = new User();
        for (String encoded : new String[] { null, "", "{noop}example", "{bcrypt}broken",
                "{bcrypt}$2a$99$" + "a".repeat(53), "{unknown}value" }) {
            account.setPassword(encoded);
            var result = loginCheck.check(Optional.of(account), "example");
            assertEquals(DashboardErrorCode.ACCOUNT_INVALID_PASSWORD, result.getErrorCode());
        }
    }

    /**
     * 状態を切り替えられるテストアカウントを作る。
     *
     * @param deleted
     *     アカウントの削除フラグ
     * @param expiry
     *     パスワードの有効期限
     * @return ハッシュ化したパスワードを持つテストアカウント
     */
    private User account(boolean deleted, LocalDate expiry) {
        User account = new User();
        account.setMailAddress("person@example.test");
        account.setPassword(encoder.encode("example-password"));
        account.setDeleteFlag(deleted);
        account.setPasswordExpire(expiry);
        return account;
    }
}
