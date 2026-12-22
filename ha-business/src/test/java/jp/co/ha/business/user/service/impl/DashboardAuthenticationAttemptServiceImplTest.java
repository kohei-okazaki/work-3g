package jp.co.ha.business.user.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;

/**
 * 接続元と正規化した宛先の別々の上限と時刻境界を検証する。
 *
 * @version 1.0.0
 */
public class DashboardAuthenticationAttemptServiceImplTest {

    /** テスト用アドレス */
    private static final String ADDRESS = " Member@Example.test ";
    /** テスト用接続元 */
    private static final String SOURCE = "192.0.2.1";
    /** DB時刻と集計結果の代替 */
    private UserRecoveryThrottleMapper mapper = mock(UserRecoveryThrottleMapper.class);
    /** 検証対象 */
    private DashboardAuthenticationAttemptServiceImpl dashboardAuthenticationAttemptService = new DashboardAuthenticationAttemptServiceImpl(mapper, 20);

    /** 集計窓が切り替わった後も、新しい窓の試行を返却しない。 */
    @Test
    void releasesOnlyTheOriginalWindow() {
        var start = LocalDateTime.of(2026, 1, 1, 23, 55);
        var next = start.plusMinutes(5);
        when(mapper.currentUtcTime()).thenReturn(next.minusNanos(1000), next);
        byte[] ip = RecoverySecrets.digest(SOURCE);
        byte[] dashboardUserAddressDigest = RecoverySecrets.digest("member@example.test");
        when(mapper.getAttempts("LOGIN_IP", ip, start)).thenReturn(50);
        when(mapper.getAttempts("LOGIN_ACCOUNT", dashboardUserAddressDigest, start)).thenReturn(5);
        assertEquals(start, dashboardAuthenticationAttemptService.reserveLogin(ADDRESS, SOURCE).orElseThrow());
        verify(mapper).countAttempt("LOGIN_IP", ip, start, next, 51);
        verify(mapper).countAttempt("LOGIN_ACCOUNT", dashboardUserAddressDigest, start, next, 6);
        assertEquals(next, dashboardAuthenticationAttemptService.reserveLogin(ADDRESS, SOURCE).orElseThrow());
        dashboardAuthenticationAttemptService.releaseLogin(ADDRESS, SOURCE, start);
        verify(mapper).releaseAttempt("LOGIN_IP", ip, start);
        verify(mapper).releaseAttempt("LOGIN_ACCOUNT", dashboardUserAddressDigest, start);
        verify(mapper, never()).releaseAttempt(any(), any(), eq(next));
    }

    /** 先に接続元を検査し、上限を超えた接続元による別の一般利用者の枠の消費を防ぐ。 */
    @Test
    void rejectsExcessAttemptsBeforeDashboardUserLookup() {
        var now = LocalDateTime.of(2026, 1, 1, 0, 0);
        when(mapper.currentUtcTime()).thenReturn(now);
        when(mapper.getAttempts(eq("LOGIN_IP"), any(), eq(now))).thenReturn(51, 1);
        when(mapper.getAttempts(eq("LOGIN_ACCOUNT"), any(), eq(now))).thenReturn(6);
        assertTrue(dashboardAuthenticationAttemptService.reserveLogin(ADDRESS, SOURCE).isEmpty());
        verify(mapper, never()).countAttempt(eq("LOGIN_ACCOUNT"), any(), any(), any(), anyInt());
        assertTrue(dashboardAuthenticationAttemptService.reserveLogin(ADDRESS, SOURCE).isEmpty());
        verify(mapper).releaseAttempt("LOGIN_ACCOUNT", RecoverySecrets.digest("member@example.test"), now);
    }

    /** メール発行ではログインとは独立して接続元と宛先の上限を適用する。 */
    @Test
    void limitsRegistrationMailIndependently() {
        var now = LocalDateTime.of(2026, 1, 1, 0, 0);
        when(mapper.currentUtcTime()).thenReturn(now);
        when(mapper.getAttempts(eq("REGISTER_IP"), any(), eq(now))).thenReturn(21, 19, 20);
        when(mapper.getAttempts(eq("REGISTER_EMAIL"), any(), eq(now))).thenReturn(3, 4);
        assertFalse(dashboardAuthenticationAttemptService.allowRegistration(ADDRESS, SOURCE));
        assertTrue(dashboardAuthenticationAttemptService.allowRegistration(ADDRESS, SOURCE));
        assertFalse(dashboardAuthenticationAttemptService.allowRegistration(ADDRESS, SOURCE));
        verify(mapper, times(2)).countAttempt("REGISTER_EMAIL", RecoverySecrets.digest("member@example.test"),
                now, now.plusMinutes(5), 4);
    }
}
