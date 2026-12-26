package jp.co.ha.db.aspect;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;

import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.EntityCrypter;
import jp.co.ha.common.db.EntityCrypterImpl;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.log.LogMessageFactory;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.dto.CustomJobData;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.RecoveryMailRequest;
import jp.co.ha.db.dto.RecoveryToken;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * DB共通処理が登録日時と暗号化対象を正しく扱うことを検証する。
 *
 * @version 1.0.0
 */
public class DataBaseCommonAspectTest {

    /** 日時設定に失敗した登録・更新では原因を保持し、後続の暗号化を行わない。 */
    @Test
    void stopsBeforeEncryptionOnTimestampFailure() {
        var crypter = mock(EntityCrypter.class);
        var aspect = aspect(crypter);
        var call = mock(JoinPoint.class);
        var user = mock(DashboardUserInfo.class);
        var failure = new IllegalStateException("日時設定失敗");
        doThrow(failure).when(user).setUpdateDate(any(LocalDateTime.class));
        when(call.getArgs()).thenReturn(new Object[] { user });

        var insert = assertThrows(SystemException.class, () -> aspect.insert(call));
        var update = assertThrows(SystemRuntimeException.class, () -> aspect.update(call));
        assertEquals(CommonErrorCode.UNEXPECTED_ERROR, insert.getErrorCode());
        assertEquals(CommonErrorCode.UNEXPECTED_ERROR, update.getErrorCode());
        assertSame(failure, insert.getCause().getCause());
        assertSame(failure, update.getCause().getCause());
        verifyNoInteractions(crypter);
    }

    /** 削除対象の識別子や日時を変更せず、暗号化・復号も行わない。 */
    @Test
    void leavesDeleteArgumentsUnchanged() {
        var crypter = mock(EntityCrypter.class);
        var call = mock(JoinPoint.class);
        var user = new DashboardUserInfo();
        user.setSeqUserId(42L);
        when(call.getArgs()).thenReturn(new Object[] { 42L, user });

        aspect(crypter).delete(call);

        assertEquals(42L, user.getSeqUserId());
        assertNull(user.getUpdateDate());
        verifyNoInteractions(crypter);
    }

    /**
     * 件数と空の検索結果、Entity以外を格納したOptionalを復号せずに返す。
     *
     * @throws Throwable
     *     検索の実行に失敗した場合
     */
    @Test
    void skipsDecryptionForNonEntityResults() throws Throwable {
        var crypter = mock(EntityCrypter.class);
        var aspect = aspect(crypter);
        var call = mock(ProceedingJoinPoint.class);
        for (var result : List.of(3L, Optional.empty(), Optional.of(42L))) {
            when(call.proceed()).thenReturn(result);
            assertSame(result, aspect.select(call));
        }
        verifyNoInteractions(crypter);
    }

    /**
     * 登録時に日時を両方設定し、更新時は登録日時を保持することを確認する。
     *
     * @throws BaseException
     *     DB共通処理で例外が発生した場合
     */
    @Test
    void initializesTimestampsAndEncryptsOnlyEntities() throws BaseException {
        var crypter = mock(EntityCrypter.class);
        var aspect = aspect(crypter);
        JoinPoint joinPoint = mock(JoinPoint.class);
        DashboardUserInfo user = new DashboardUserInfo();
        when(joinPoint.getArgs()).thenReturn(new Object[] { 42L, user });
        aspect.insert(joinPoint);

        assertNotNull(user.getRegDate());
        assertNotNull(user.getUpdateDate());
        LocalDateTime originalRegistration = LocalDateTime.of(2024, 1, 1, 0, 0);
        user.setRegDate(originalRegistration);
        user.setUpdateDate(null);
        aspect.update(joinPoint);

        assertEquals(originalRegistration, user.getRegDate());
        assertNotNull(user.getUpdateDate());
        verify(crypter, times(2)).encrypt(user);
        verifyNoMoreInteractions(crypter);
    }

    /**
     * リスト、Optional、単一検索の結果を保持し、含まれるEntityだけを復号することを確認する。
     *
     * @throws Throwable
     *     JoinPointの実行または復号に失敗した場合
     */
    @Test
    void decryptsSelectedEntitiesWithoutReplacingTheResult() throws Throwable {
        var crypter = mock(EntityCrypter.class);
        var aspect = aspect(crypter);
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        DashboardUserInfo listUser = new DashboardUserInfo();
        DashboardUserInfo optionalUser = new DashboardUserInfo();
        DashboardUserInfo singleUser = new DashboardUserInfo();
        List<?> rows = List.of(listUser, "scalar");
        Optional<DashboardUserInfo> optional = Optional.of(optionalUser);
        when(joinPoint.proceed()).thenReturn(rows, optional, singleUser, null);

        assertSame(rows, aspect.select(joinPoint));
        assertSame(optional, aspect.select(joinPoint));
        assertSame(singleUser, aspect.select(joinPoint));
        assertNull(aspect.select(joinPoint));

        verify(crypter).decrypt(listUser);
        verify(crypter).decrypt(optionalUser);
        verify(crypter).decrypt(singleUser);
        verifyNoMoreInteractions(crypter);
    }

    /**
     * 復号したアドレスの書き戻しと健康情報のマスクを検証する。
     *
     * @throws Throwable
     *     検索処理に失敗した場合
     */
    @Test
    void decryptsOnlyMutableAddressAndMasksHealthRecord() throws Throwable {
        var cipher = mock(Crypter.class);
        when(cipher.decrypt("ciphertext")).thenReturn("test@example.invalid");
        var aspect = new DataBaseCommonAspect(new EntityCrypterImpl(cipher));
        var call = mock(ProceedingJoinPoint.class);
        var compositeUser = new CompositeUser();
        compositeUser.setMailAddress("ciphertext");
        var health = new CompositeHealthInfo(11L, 22L, null, new BigDecimal("63.42"),
                null, null, null, null, null, null, null, null, null, null);
        var selected = Optional.of(compositeUser);
        var rows = List.of(health);
        when(call.proceed()).thenReturn(selected, rows);

        assertSame(selected, aspect.select(call));
        assertEquals("test@example.invalid", compositeUser.getMailAddress());
        assertSame(rows, aspect.select(call));
        verify(cipher).decrypt("ciphertext");
        verifyNoMoreInteractions(cipher);
        assertEquals(new BigDecimal("63.42"), health.weight());
        assertTrue(LogMessageFactory.toString(compositeUser).contains("mailAddress=****"));
        assertTrue(LogMessageFactory.toString(health).contains("weight=****"));
        assertFalse(health.toString().contains("63.42"));
    }

    /** 問い合わせ内容、認証情報、回復情報、起動パラメータをrecordの文字列表現にも出力しない。 */
    @Test
    void masksSensitiveRecordComponents() {
        String value = "sensitive-fixture";
        for (var row : List.of(
                new CompositeInquiry(1L, 2L, null, null, null, null, null, value, value, null, null),
                new CompositeRootUserInfo(1L, 2L, 3L, false, value, null, null, "01", null, null, null),
                new CustomJobData(1L, null, null, "COMPLETED", "job", "arg", value),
                new DashboardUserRecoveryInfo(1L, value, 1L),
                new RecoveryMailRequest(1L, value, 2),
                new RecoveryToken(1L, 2L, 3L, value, null))) {
            assertFalse(row.toString().contains(value));
            String message = LogMessageFactory.toString(row);
            assertFalse(message.contains(value));
            assertTrue(message.contains("****"));
        }
    }

    /**
     * 共通処理が依存する暗号化サービスを置き換える。
     *
     * @param crypter
     *     暗号化と復号の呼び出しを観測するモック
     * @return DB共通処理
     */
    private DataBaseCommonAspect aspect(EntityCrypter crypter) {
        DataBaseCommonAspect aspect = new DataBaseCommonAspect(crypter);
        return aspect;
    }
}
