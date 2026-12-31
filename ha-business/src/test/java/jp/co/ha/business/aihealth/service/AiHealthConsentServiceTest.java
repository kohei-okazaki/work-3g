package jp.co.ha.business.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import jp.co.ha.db.entity.AiHealthAnalysisConsent;
import jp.co.ha.db.mapper.AiHealthAnalysisConsentMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * 同意画面の再送と手動・定期の世代変更を区別する。
 *
 * @version 1.0.0
 */
public class AiHealthConsentServiceTest {

    /** 日本の年初に固定 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-31T15:00:00Z"), ZoneId.of("Asia/Tokyo"));
    /** 同意・停止時刻 */
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 1, 0, 0);
    /** 本人の有効性 */
    private final DashboardUserInfoMapper users = mock(DashboardUserInfoMapper.class);
    /** 同意の世代更新 */
    private final AiHealthAnalysisConsentMapper consents = mock(AiHealthAnalysisConsentMapper.class);
    /** 現行版を使う同意管理 */
    private final AiHealthConsentService consentService = new AiHealthConsentService(users, consents, "v2", CLOCK);

    /** 未登録と退会者は利用不可。初回は現行版への明示同意だけを受け付ける。 */
    @Test
    void startsDisabled() {
        var initial = consentService.find(7);
        assertFalse(initial.active());
        assertFalse(initial.scheduled());
        assertFalse(initial.permits(0, null));
        assertNull(initial.consentedAt());
        assertEquals("AiHealthConsentStatus", initial.toString());
        assertFalse(consentService.lock(7).active());
        assertThrows(IllegalStateException.class, () -> consentService.stop(7, 0));
        when(users.lockActiveSeqUserId(7)).thenReturn(7L);
        assertThrows(IllegalStateException.class, () -> consentService.agree(7, "v1", 0));
        assertThrows(IllegalStateException.class, () -> consentService.agree(7, "v2", 1));
        assertThrows(IllegalStateException.class, () -> consentService.changeSchedule(7, 0, 0, true));
        verify(consents, never()).insert(anyLong(), anyString(), any());
        assertThrows(IllegalStateException.class, () -> consentService.agree(7, "v2", 0));
        when(consents.insert(7, "v2", NOW)).thenReturn(1);
        consentService.agree(7, "v2", 0);
        for (String invalid : new String[] { " ", "x".repeat(65) }) {
            var service = new AiHealthConsentService(users, consents, invalid, CLOCK);
            assertThrows(IllegalStateException.class, () -> service.agree(7, invalid, 0));
        }
    }

    /** 旧文面と利用停止を判別し、以前の許可を再同意で復活させない。 */
    @Test
    void requiresFreshConsent() {
        when(users.lockActiveSeqUserId(7)).thenReturn(7L);
        var old = new AiHealthAnalysisConsent(7, true, NOW.minusDays(2), null, "v1", 1, true, 2);
        when(consents.lock(7)).thenReturn(old);
        assertFalse(consentService.lock(7).scheduled());
        when(consents.renew(7, 1, "v2", NOW)).thenReturn(1);
        consentService.agree(7, "v2", 1);
        var renewed = new AiHealthAnalysisConsent(7, true, NOW, null, "v2", 2, false, 3);
        when(consents.lock(7)).thenReturn(renewed);
        var state = consentService.lock(7);
        assertFalse(state.permits(1, null));
        assertTrue(state.permits(2, null));
        assertFalse(state.permits(2, 3L));
        assertThrows(IllegalStateException.class, () -> consentService.agree(7, "v2", 2));
        assertThrows(IllegalStateException.class, () -> consentService.stop(7, 1));
        assertThrows(IllegalStateException.class, () -> consentService.changeSchedule(7, 2, 2, true));
        consentService.changeSchedule(7, 2, 3, false);
        verify(consents, never()).changeSchedule(anyLong(), anyLong(), anyLong(), anyBoolean());
        when(consents.changeSchedule(7, 2, 3, true)).thenReturn(1);
        consentService.changeSchedule(7, 2, 3, true);
        when(consents.lock(7)).thenReturn(new AiHealthAnalysisConsent(7, true, NOW, null, "v2", 2, true, 4));
        assertTrue(consentService.lock(7).permits(2, 4L));
        assertFalse(consentService.lock(7).permits(2, 3L));
        when(consents.stop(7, 2, NOW)).thenReturn(1);
        consentService.stop(7, 2);
        when(consents.find(7)).thenReturn(new AiHealthAnalysisConsent(7, false, NOW, NOW, "v2", 3, false, 5));
        assertEquals(NOW, consentService.find(7).stoppedAt());
        assertFalse(consentService.find(7).active());
    }
}
