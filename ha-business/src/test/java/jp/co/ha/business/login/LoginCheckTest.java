package jp.co.ha.business.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

    /**
     * アカウントが見つからなければ、存在しないことを示すエラーを返すことを検証する。
     *
     * @throws BaseException
     *     入力の認証処理に失敗した場合
     */
    @Test
    void rejectsMissingAccount() throws BaseException {
        LoginCheckResult result = new LoginCheck().check(Optional.empty(), "input");
        assertTrue(result.hasError());
        assertEquals(DashboardErrorCode.ACCOUNT_EXIST, result.getErrorCode());
    }

    /**
     * ハッシュが一致し、有効なアカウントではログインを許可することを検証する。
     *
     * @throws BaseException
     *     パスワードのハッシュ化に失敗した場合
     */
    @Test
    void acceptsValidAccountWithMatchingPassword() throws BaseException {
        User account = account(false, LocalDate.of(2999, 1, 1));

        LoginCheckResult result = new LoginCheck().check(Optional.of(account), "example-password");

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
     * @throws BaseException
     *     パスワードのハッシュ化に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({
        "incorrect, true, 2000, ACCOUNT_INVALID_PASSWORD",
        "example-password, true, 2000, ACCOUNT_DELETE",
        "example-password, false, 2000, ACCOUNT_EXPIRED"
    })
    void reportsTheFirstApplicableRejection(String password, boolean deleted, int expiryYear,
            DashboardErrorCode expected) throws BaseException {
        User account = account(deleted, LocalDate.of(expiryYear, 1, 1));

        LoginCheckResult result = new LoginCheck().check(Optional.of(account), password);

        assertTrue(result.hasError());
        assertEquals(expected, result.getErrorCode());
    }

    /**
     * 状態を切り替えられるテストアカウントを作る。
     *
     * @param deleted
     *     アカウントの削除フラグ
     * @param expiry
     *     パスワードの有効期限
     * @return ハッシュ化したパスワードを持つテストアカウント
     * @throws BaseException
     *     パスワードのハッシュ化に失敗した場合
     */
    private User account(boolean deleted, LocalDate expiry) throws BaseException {
        User account = new User();
        account.setMailAddress("person@example.test");
        account.setPassword(new Sha256HashEncoder().encode("example-password", account.getMailAddress()));
        account.setDeleteFlag(deleted);
        account.setPasswordExpire(expiry);
        return account;
    }
}
