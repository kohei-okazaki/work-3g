package jp.co.ha.dashboard.login.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jp.co.ha.business.recovery.service.AccountRecoveryService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.DashboardMySqlTest;
import jp.co.ha.dashboard.security.DashboardAuthInfo;

/**
 * テスト専用MySQLで一般ユーザの登録・変更・回復後の認証を検証する。
 *
 * @version 1.0.0
 */
@DashboardMySqlTest
public class DashboardPasswordIntegrationTest {

    /** メールアドレスの暗号化だけをテスト用に置き換え、外部の暗号鍵を使わない。 */
    @MockitoBean
    private AesCrypter crypter;

    /**
     * 各書き込み後のパスワードで認証でき、直前の入力では認証できないことを確認する。
     *
     * @param users
     *     一般ユーザの登録・更新処理
     * @param provider
     *     ログイン画面の認証処理
     * @param queue
     *     回復トークンを発行するメールキュー
     * @param recovery
     *     回復権限の照合とパスワード再設定
     * @param jdbc
     *     専用DBの列と保存値を確認する接続
     * @throws BaseException
     *     テスト用アカウントの登録・更新または回復確認に失敗した場合
     */
    @Test
    void authenticatesAfterEachWrite(@Autowired DashboardUserAccountService users,
            @Autowired DashboardAuthenticationProvider provider,
            @Autowired RecoveryMailQueueService queue,
            @Autowired AccountRecoveryService recovery,
            @Autowired JdbcTemplate jdbc) throws BaseException {
        assertEquals(2,
                jdbc.queryForObject(
                        """
                                SELECT COUNT(*) FROM information_schema.columns
                                WHERE table_schema = DATABASE()
                                AND table_name IN ('DASHBOARD_USER_INFO', 'ROOT_LOGIN_INFO')
                                  AND column_name = 'PASSWORD' AND data_type = 'varchar'
                                  AND character_maximum_length = 255 AND is_nullable = 'NO'
                                  AND column_comment = 'パスワード'
                                """,
                        Integer.class));
        String address = "password@example.test";
        when(crypter.encrypt(address)).thenReturn("test-cipher");
        when(crypter.decrypt("test-cipher")).thenReturn(address);
        var user = new DashboardUserDto();
        user.setMailAddress(address);
        user.setPassword(users.prepareRegistrationPassword("Initial-12-日本語テスト"));
        user.setBirthDate(LocalDate.of(1990, 1, 1));
        user.setGenderType("1");
        user.setDeleteFlag(false);
        user.setHeaderFlag(false);
        user.setFooterFlag(false);
        user.setMaskFlag(false);
        user.setEnclosureCharFlag(false);
        user.setGoalWeight(new BigDecimal("62.500"));
        users.register(user);
        var first = UsernamePasswordAuthenticationToken.unauthenticated(address,
                "Initial-12-日本語テスト");
        var principal = (DashboardAuthInfo) provider.authenticate(first).getPrincipal();
        user.setSeqUserId(principal.getSeqUserId());

        assertTrue(users.preparePasswordChange(user.getSeqUserId(), "wrong", "Changed12-日本語テスト").isEmpty());
        user.setPassword(users.preparePasswordChange(user.getSeqUserId(), "Initial-12-日本語テスト",
                "Changed12-日本語テスト").orElseThrow());
        users.updateSettings(user);
        assertThrows(BadCredentialsException.class, () -> provider.authenticate(first));
        var changed = UsernamePasswordAuthenticationToken.unauthenticated(address,
                "Changed12-日本語テスト");
        assertTrue(provider.authenticate(changed).isAuthenticated());

        queue.requestMail(address, "test-source");
        var mail = queue.prepareNext().orElseThrow();
        var grant = recovery.openLink(user.getSeqUserId(), mail.token());
        var confirmation = recovery.preparePassword(grant, "Recovered12-日本語テスト");
        recovery.resetPassword(grant, confirmation.passwordHash());
        assertThrows(BadCredentialsException.class, () -> provider.authenticate(changed));
        var reset = UsernamePasswordAuthenticationToken.unauthenticated(address,
                "Recovered12-日本語テスト");
        assertTrue(provider.authenticate(reset).isAuthenticated());
        assertTrue(confirmation.passwordHash().equals(jdbc.queryForObject(
                "SELECT PASSWORD FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = ?", String.class,
                user.getSeqUserId())));
    }
}
