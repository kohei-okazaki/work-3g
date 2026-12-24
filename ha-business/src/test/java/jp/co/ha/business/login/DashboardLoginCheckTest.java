package jp.co.ha.business.login;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.crypto.password.PasswordEncoder;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * ログイン時の認証判定と一般利用者状態ごとのエラーコードを検証する。
 *
 * @version 1.0.0
 */
public class DashboardLoginCheckTest {

    /** 本番と同じ登録・照合設定 */
    private PasswordEncoder encoder;
    /** 保存値の受け入れ可否を判定する対象 */
    private DashboardLoginCheck dashboardLoginCheck;

    /**
     * 各テストを独立したエンコーダーで実行する。
     */
    @BeforeEach
    void setUp() {
        encoder = new PasswordConfig().passwordEncoder();
        dashboardLoginCheck = new DashboardLoginCheck(encoder);
    }

    /**
     * 一般利用者が見つからなければ、存在しないことを示すエラーを返すことを検証する。
     */
    @Test
    void rejectsMissingDashboardUser() {
        DashboardLoginCheckResult result = dashboardLoginCheck.check(Optional.empty(), "input");
        assertTrue(result.hasError());
        assertEquals(DashboardErrorCode.DASHBOARD_USER_EXIST, result.getErrorCode());
    }

    /** 未登録・破損時も有効な保存形式で照合し、ダミーが一致しても認証しない。 */
    @Test
    void performsDummyVerificationForMissingOrUnsupportedCredentials() {
        var verifier = spy(encoder);
        var check = new DashboardLoginCheck(verifier);
        var invalid = new DashboardUserInfo();
        invalid.setPassword("{unknown}value");
        assertTrue(check.check(Optional.empty(), "input").hasError());
        assertTrue(check.check(Optional.of(invalid), "input").hasError());
        verify(verifier, times(2)).matches(eq("input"), argThat(PasswordConfig::isCurrentHash));
        invalid.setPassword("{bcrypt}$2a$12$" + "a".repeat(53));
        String longInput = "あ".repeat(25);
        assertTrue(check.check(Optional.of(invalid), longInput).hasError());
        verify(verifier).matches(eq(longInput), argThat(PasswordConfig::isCurrentHash));
    }

    /**
     * ハッシュが一致し、有効な一般利用者ではログインを許可することを検証する。
     */
    @Test
    void acceptsValidDashboardUserWithMatchingPassword() {
        DashboardUserInfo dashboardUserInfo = dashboardUserInfo(false, LocalDate.of(2999, 1, 1));

        DashboardLoginCheckResult result = dashboardLoginCheck.check(Optional.of(dashboardUserInfo),
                "example-password");

        assertFalse(result.hasError());
        assertNull(result.getErrorCode());
    }

    /**
     * 異なる拒否理由に対応したコードを返し、パスワード不一致を先に判定することを検証する。
     *
     * @param password
     *     入力したパスワード
     * @param deleted
     *     一般利用者の削除フラグ
     * @param expiryYear
     *     有効期限の年
     * @param expected
     *     拒否理由のエラーコード
     */
    @ParameterizedTest
    @CsvSource({
            "incorrect, true, 2000, DASHBOARD_USER_INVALID_PASSWORD",
            "example-password, true, 2000, DASHBOARD_USER_DELETE",
            "example-password, false, 2000, DASHBOARD_USER_EXPIRED"
    })
    void reportsTheFirstApplicableRejection(String password, boolean deleted,
            int expiryYear,
            DashboardErrorCode expected) {
        DashboardUserInfo dashboardUserInfo = dashboardUserInfo(deleted, LocalDate.of(expiryYear, 1, 1));

        DashboardLoginCheckResult result = dashboardLoginCheck.check(Optional.of(dashboardUserInfo), password);

        assertTrue(result.hasError());
        assertEquals(expected, result.getErrorCode());
    }

    /**
     * 旧方式で正しい入力と一致する保存値も認証に利用できないことを確認する。
     *
     * @throws NoSuchAlgorithmException
     *     旧形式のテストデータを作成できない場合
     */
    @Test
    void rejectsLegacyPassword() throws NoSuchAlgorithmException {
        var user = dashboardUserInfo(false, LocalDate.MAX);
        String password = "example-password";
        byte[] legacy = MessageDigest.getInstance("SHA-256")
                .digest((password + user.getMailAddress()).getBytes(StandardCharsets.UTF_8));
        user.setPassword(HexFormat.of().formatHex(legacy));
        var result = dashboardLoginCheck.check(Optional.of(user), password);
        assertEquals(DashboardErrorCode.DASHBOARD_USER_INVALID_PASSWORD, result.getErrorCode());
    }

    /**
     * 先頭72バイトまで一致する長い入力でも照合に成功しないことを確認する。
     */
    @Test
    void rejectsAnOverlongInputWithAMatchingPrefix() {
        var dashboardUserInfo = new DashboardUserInfo();
        String prefix = "あ".repeat(24);
        dashboardUserInfo.setPassword(encoder.encode(prefix));
        var result = dashboardLoginCheck.check(Optional.of(dashboardUserInfo), prefix + "x");
        assertEquals(DashboardErrorCode.DASHBOARD_USER_INVALID_PASSWORD, result.getErrorCode());
    }

    /**
     * 識別子やBCrypt本体が不正な場合も通常の認証エラーとする。
     */
    @Test
    void rejectsUnsupportedValues() {
        var dashboardUserInfo = new DashboardUserInfo();
        for (String encoded : new String[] { null, "", "{noop}example", "{bcrypt}broken",
                "{bcrypt}$2a$99$" + "a".repeat(53), "{unknown}value" }) {
            dashboardUserInfo.setPassword(encoded);
            var result = dashboardLoginCheck.check(Optional.of(dashboardUserInfo), "example");
            assertEquals(DashboardErrorCode.DASHBOARD_USER_INVALID_PASSWORD,
                    result.getErrorCode());
        }
    }

    /**
     * 状態を切り替えられるテスト一般利用者を作る。
     *
     * @param deleted
     *     一般利用者の削除フラグ
     * @param expiry
     *     パスワード有効期限
     * @return ハッシュ化したパスワードを持つテスト一般利用者
     */
    private DashboardUserInfo dashboardUserInfo(boolean deleted, LocalDate expiry) {
        DashboardUserInfo dashboardUserInfo = new DashboardUserInfo();
        dashboardUserInfo.setMailAddress("person@example.test");
        dashboardUserInfo.setPassword(encoder.encode("example-password"));
        dashboardUserInfo.setDeleteFlag(deleted);
        dashboardUserInfo.setPasswordExpire(expiry);
        return dashboardUserInfo;
    }
}
