package jp.co.ha.db.aspect;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.common.db.EntityCrypter;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.User;

/**
 * DB共通処理が登録日時と暗号化対象を正しく扱うことを検証する。
 *
 * @version 1.0.0
 */
public class DataBaseCommonAspectTest {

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
        User user = new User();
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
        User listUser = new User();
        User optionalUser = new User();
        User singleUser = new User();
        List<?> rows = List.of(listUser, "scalar");
        Optional<User> optional = Optional.of(optionalUser);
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
     * 共通処理が依存する暗号化サービスを置き換える。
     *
     * @param crypter
     *     暗号化と復号の呼び出しを観測するモック
     * @return DB共通処理
     */
    private DataBaseCommonAspect aspect(EntityCrypter crypter) {
        DataBaseCommonAspect aspect = new DataBaseCommonAspect();
        ReflectionTestUtils.setField(aspect, "entityCrypter", crypter);
        return aspect;
    }
}
