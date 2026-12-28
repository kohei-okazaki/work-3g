package jp.co.ha.business.user.dto;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.config.PasswordConfig;

/**
 * 確認後に利用者や認証情報が変わった場合の確定拒否を検証する。
 *
 * @version 1.0.0
 */
public class DashboardUserPasswordTest {

    /** 認証済みの利用者と現パスワード、新規設定の条件がそろうまで確定できない。 */
    @Test
    void rejectsUnverifiedAndStaleCredentials() {
        var encoder = new PasswordConfig().passwordEncoder();
        String stored = encoder.encode("old");
        String password = "Changing my phrase!";
        assertThrows(IllegalArgumentException.class, () -> DashboardUserPassword.registration("short", encoder));
        assertTrue(DashboardUserPassword.change(null, stored, "old", password, encoder).isEmpty());
        assertTrue(DashboardUserPassword.change(1L, stored, null, password, encoder).isEmpty());
        assertTrue(DashboardUserPassword.change(1L, stored, "old", "short", encoder).isEmpty());
        assertTrue(DashboardUserPassword.change(1L, stored, "wrong", password, encoder).isEmpty());
        var change = DashboardUserPassword.change(1L, stored, "old", password, encoder).orElseThrow();
        assertTrue(encoder.matches(password, change.forDashboardUser(1L, stored)));
        assertThrows(IllegalStateException.class, () -> change.forDashboardUser(2L, stored));
        assertThrows(IllegalStateException.class, () -> change.forDashboardUser(1L, encoder.encode("reset")));
        assertThrows(IllegalStateException.class, () -> change.forDashboardUser(null, null));
        var registration = DashboardUserPassword.registration(password, encoder);
        assertThrows(IllegalStateException.class, () -> registration.forDashboardUser(1L, stored));
    }
}
