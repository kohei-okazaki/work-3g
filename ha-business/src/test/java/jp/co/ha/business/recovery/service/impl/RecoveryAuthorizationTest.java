package jp.co.ha.business.recovery.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoverySearchServiceImpl;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoveryUpdateServiceImpl;
import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.RecoveryToken;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * リンク照合から確定までの各段階で、回復権限が無効になった場合の更新防止を検証する。
 *
 * @version 1.0.0
 */
@ExtendWith(MockitoExtension.class)
public class RecoveryAuthorizationTest {

    /** 発行時に記録した期限 */
    private static final LocalDateTime EXPIRES = LocalDateTime.of(2099, 1, 1, 0, 0);
    /** 確定時の保存形式の検査を通るテスト用ハッシュ */
    private static final String HASH = new PasswordConfig().passwordEncoder().encode("TestPass12");
    /** 回復対象の登録情報 */
    private static final DashboardUserRecoveryInfo DASHBOARD_USER_RECOVERY_INFO = new DashboardUserRecoveryInfo(12L, "cipher", 2L);
    /** 発行済みの回復トークン */
    private static final RecoveryToken TOKEN = new RecoveryToken(34L, 12L, 2L,
            RecoverySecrets.addressFingerprint("cipher"), EXPIRES);
    /** 確認時に保持した権限 */
    private static final RecoveryGrant GRANT = new RecoveryGrant(12L, 34L, 2L, EXPIRES);
    /** 一般利用者の永続化境界 */
    @Mock
    private DashboardUserInfoMapper dashboardUserInfoMapper;
    /** 回復トークンの永続化境界 */
    @Mock
    private UserRecoveryTokenMapper tokens;
    /** 登録先の復号処理 */
    @Mock
    private AesCrypter crypter;
    /** 通常検索とロック検索の振り分け */
    @InjectMocks
    private DashboardUserRecoverySearchServiceImpl dashboardUserRecoverySearchService;
    /** パスワード更新とトークン消費 */
    @InjectMocks
    private DashboardUserRecoveryUpdateServiceImpl dashboardUserRecoveryUpdateService;

    /**
     * 不正なリンクをDB照合前に拒否する。
     *
     * @param value
     *     未指定または形式が不正な秘密値
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="})
    void rejectsMalformedLinksBeforeLookup(String value) {
        assertThrows(RecoveryDeniedException.class, () -> recovery().openLink(12L, value));
        verifyNoInteractions(dashboardUserInfoMapper, crypter, tokens);
    }

    /**
     * 形式が正しくても有効なダイジェストに一致しない場合は権限を発行しない。
     */
    @Test
    void rejectsUnknownDigestForAnActiveDashboardUser() {
        String value = RecoverySecrets.newToken();
        when(dashboardUserInfoMapper.findActiveDashboardUser(12L)).thenReturn(DASHBOARD_USER_RECOVERY_INFO);

        var error = assertThrows(RecoveryDeniedException.class, () -> recovery().openLink(12L, value));

        verify(tokens).findValidTokenByDigest(12L, RecoverySecrets.digest(value));
        assertFalse(error.toString().contains(value));
        verifyNoInteractions(crypter);
    }

    /**
     * 一般利用者の削除や発行後の利用者・バージョンの不一致時に確認情報を作らない。
     *
     * @param seqUserId
     *     検索結果のユーザID。未指定時は削除済み
     * @param version
     *     現在の回復バージョン
     */
    @ParameterizedTest
    @CsvSource({",2", "13,2", "12,3"})
    void refusesChangedDashboardUsersBeforeDecryption(Long seqUserId, long version) {
        when(dashboardUserInfoMapper.findActiveDashboardUser(12L)).thenReturn(
                seqUserId == null ? null : new DashboardUserRecoveryInfo(seqUserId, "cipher", version));
        when(tokens.findValidToken(34L)).thenReturn(TOKEN);

        assertThrows(RecoveryDeniedException.class, () -> recovery().preparePassword(GRANT, "TestPass12"));
        verifyNoInteractions(crypter);
        verify(dashboardUserInfoMapper, never()).resetPassword(anyLong(), anyLong(), anyString());
    }

    /**
     * セッションの利用者・バージョン・期限のいずれかが発行情報と異なる場合は更新しない。
     *
     * @param seqUserId
     *     セッションにあるユーザID
     * @param version
     *     セッションにある回復バージョン
     * @param seconds
     *     発行期限との差分秒
     */
    @ParameterizedTest
    @CsvSource({"12,1,0", "13,2,0", "12,2,1"})
    void deniesMismatchedGrantAfterLocking(long seqUserId, long version, long seconds) {
        var grant = new RecoveryGrant(seqUserId, 34L, version, EXPIRES.plusSeconds(seconds));
        when(dashboardUserInfoMapper.lockActiveDashboardUser(seqUserId)).thenReturn(DASHBOARD_USER_RECOVERY_INFO);
        when(tokens.lockToken(34L)).thenReturn(TOKEN);

        assertThrows(RecoveryDeniedException.class, () -> recovery().resetPassword(grant, HASH));
        verify(dashboardUserInfoMapper).lockActiveDashboardUser(seqUserId);
        verify(tokens).lockToken(34L);
        verifyNoMoreInteractions(dashboardUserInfoMapper, tokens);
    }

    /**
     * 確認後に消費されたトークンでは更新できない。
     */
    @Test
    void refusesUnavailableTokenAtCommit() {
        when(dashboardUserInfoMapper.lockActiveDashboardUser(12L)).thenReturn(DASHBOARD_USER_RECOVERY_INFO);
        assertThrows(RecoveryDeniedException.class, () -> recovery().resetPassword(GRANT, HASH));
        verify(dashboardUserInfoMapper).lockActiveDashboardUser(12L);
        verify(tokens).lockToken(34L);
        verifyNoMoreInteractions(dashboardUserInfoMapper, tokens);
    }

    /**
     * 復号できない宛先を確認画面へ渡さない。
     *
     * @param address
     *     利用できない復号結果
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void failsClosedWhenAddressCannotBeRestored(String address) {
        when(dashboardUserInfoMapper.findActiveDashboardUser(12L)).thenReturn(DASHBOARD_USER_RECOVERY_INFO);
        when(tokens.findValidToken(34L)).thenReturn(TOKEN);
        when(crypter.decrypt("cipher")).thenReturn(address);
        assertThrows(IllegalStateException.class, () -> recovery().preparePassword(GRANT, "TestPass12"));
    }

    /**
     * パスワード更新の競合時は消費せず、消費時の競合も成功扱いにしない。
     *
     * @param updated
     *     パスワードの更新件数
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void requiresBothWritesToSucceed(int updated) {
        when(dashboardUserInfoMapper.lockActiveDashboardUser(12L)).thenReturn(DASHBOARD_USER_RECOVERY_INFO);
        when(tokens.lockToken(34L)).thenReturn(TOKEN);
        when(dashboardUserInfoMapper.resetPassword(12L, 2L, HASH)).thenReturn(updated);

        assertThrows(RecoveryDeniedException.class, () -> recovery().resetPassword(GRANT, HASH));

        verify(dashboardUserInfoMapper).resetPassword(12L, 2L, HASH);
        verify(tokens, times(updated)).consumeToken(34L, 12L);
    }

    /**
     * 一般利用者のロック失敗は呼び出し側へ伝え、後続の書き込みを行わない。
     */
    @Test
    void propagatesDatabaseFailureWithoutConsumingToken() {
        var failure = new DataAccessResourceFailureException("lock failed");
        when(dashboardUserInfoMapper.lockActiveDashboardUser(12L)).thenThrow(failure);
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class,
                () -> recovery().resetPassword(GRANT, HASH)));
        verify(dashboardUserInfoMapper).lockActiveDashboardUser(12L);
        verifyNoMoreInteractions(dashboardUserInfoMapper, tokens);
    }

    /**
     * 実際の検索・更新サービスを使用する回復処理を作る。
     *
     * @return 検証対象の回復処理
     */
    private DashboardUserRecoveryServiceImpl recovery() {
        return new DashboardUserRecoveryServiceImpl(new PasswordConfig().passwordEncoder(), crypter,
                dashboardUserRecoverySearchService, dashboardUserRecoveryUpdateService);
    }
}
