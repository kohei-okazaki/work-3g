package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;

import jp.co.ha.business.db.crud.create.HealthInfoFileSettingCreateService;
import jp.co.ha.business.db.crud.create.UserCreateService;
import jp.co.ha.business.db.crud.create.UserHealthGoalCreateService;
import jp.co.ha.business.dto.UserDto;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * ユーザ登録の初期値、関連データとの整合、トランザクション境界を検証する。
 *
 * @version 1.0.0
 */
public class UserComponentTest {

    /**
     * ユーザIDの採番結果を関連データに引き継ぎ、登録をコミットすることを検証する。
     *
     * @throws BaseException
     *     パスワードのエンコードまたはユーザ登録に失敗した場合
     */
    @Test
    void commitsUserRegistrationWithDefaultSettingsAndGoal() throws BaseException {
        var fixture = new RegistrationFixture();
        doAnswer(invocation -> {
            invocation.<User>getArgument(0).setSeqUserId(21L);
            return null;
        }).when(fixture.users).create(any(User.class));

        fixture.component.executeRegistUser(user());

        var savedUser = ArgumentCaptor.forClass(User.class);
        verify(fixture.users).create(savedUser.capture());
        assertEquals("hash:person@example.test", savedUser.getValue().getPassword());
        assertEquals(1, savedUser.getValue().getGenderType());
        assertFalse(savedUser.getValue().getDeleteFlag());
        var settings = ArgumentCaptor.forClass(HealthInfoFileSetting.class);
        verify(fixture.settings).create(settings.capture());
        assertEquals(21L, settings.getValue().getSeqUserId());
        assertFalse(settings.getValue().getHeaderFlag());
        assertFalse(settings.getValue().getFooterFlag());
        assertFalse(settings.getValue().getMaskFlag());
        assertFalse(settings.getValue().getEnclosureCharFlag());
        var goal = ArgumentCaptor.forClass(UserHealthGoal.class);
        verify(fixture.goals).create(goal.capture());
        assertEquals(21L, goal.getValue().getSeqUserId());
        assertEquals(new BigDecimal("62.5"), goal.getValue().getWeight());
        assertFalse(goal.getValue().getDeleteFlag());
        verify(fixture.transactionManager).commit(fixture.transaction);
        verify(fixture.transactionManager, never()).rollback(any());
    }

    /**
     * 中間の関連データ登録が失敗すればロールバックし、後続登録を行わないことを検証する。
     *
     * @throws BaseException
     *     パスワードのエンコーダを設定できなかった場合
     */
    @Test
    void rollsBackWhenFileSettingsCannotBeCreated() throws BaseException {
        var fixture = new RegistrationFixture();
        var failure = new IllegalStateException("write failed");
        doThrow(failure).when(fixture.settings).create(any(HealthInfoFileSetting.class));

        var error = assertThrows(BusinessException.class,
                () -> fixture.component.executeRegistUser(user()));

        assertEquals(BusinessErrorCode.USER_REGIST_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
        verify(fixture.transactionManager).rollback(fixture.transaction);
        verify(fixture.transactionManager, never()).commit(any());
        verifyNoInteractions(fixture.goals);
    }

    /**
     * 登録画面の入力を表す合成ユーザを作る。
     *
     * @return 必須の登録項目を設定したDTO
     */
    private UserDto user() {
        var user = new UserDto();
        user.setPassword("example-password");
        user.setMailAddress("person@example.test");
        user.setGenderType("1");
        user.setGoalWeight(new BigDecimal("62.5"));
        return user;
    }

    /**
     * ユーザ登録のトランザクションと永続化処理を観測するためのテスト構成。
     *
     * @version 1.0.0
     */
    public static class RegistrationFixture {

        /** ユーザ登録処理の検証対象。 */
        private final UserComponent component = new UserComponent();
        /** ユーザの新規レコードを受け取るサービス。 */
        private final UserCreateService users = mock(UserCreateService.class);
        /** ファイル設定を受け取るサービス。 */
        private final HealthInfoFileSettingCreateService settings = mock(HealthInfoFileSettingCreateService.class);
        /** 健康目標を受け取るサービス。 */
        private final UserHealthGoalCreateService goals = mock(UserHealthGoalCreateService.class);
        /** 全件の保存を囲むトランザクションを管理するモック。 */
        private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        /** コミットまたはロールバック対象となるトランザクション。 */
        private final TransactionStatus transaction = mock(TransactionStatus.class);

        /**
         * DBへの接続を伴わずに登録手続きのトランザクションとハッシュ処理を設定する。
         *
         * @throws BaseException
         *     ハッシュ処理のモックを設定できなかった場合
         */
        public RegistrationFixture() throws BaseException {
            var definition = new DefaultTransactionDefinition();
            var encoder = mock(HashEncoder.class);
            when(transactionManager.getTransaction(definition)).thenReturn(transaction);
            when(encoder.encode(eq("example-password"), any(String.class)))
                    .thenAnswer(invocation -> "hash:" + invocation.<String>getArgument(1));
            ReflectionTestUtils.setField(component, "encoder", encoder);
            ReflectionTestUtils.setField(component, "userCreateService", users);
            ReflectionTestUtils.setField(component, "healthInfoFileSettingCreateService", settings);
            ReflectionTestUtils.setField(component, "userHealthGoalCreateService", goals);
            ReflectionTestUtils.setField(component, "transactionManager", transactionManager);
            ReflectionTestUtils.setField(component, "transactionDefinition", definition);
        }
    }
}
