package jp.co.ha.business.user.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionTemplate;

import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.HealthInfoFileSettingWriteService;
import jp.co.ha.business.db.crud.UserHealthGoalWriteService;
import jp.co.ha.business.db.crud.DashboardUserInfoWriteService;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.user.dto.DashboardUserPassword;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * ユーザ登録の初期値、関連データとの整合、トランザクション境界を検証する。
 *
 * @version 1.0.0
 */
public class DashboardUserAccountServiceImplTest {

    /**
     * 誕生日を迎えた日から満年齢が増え、当日生まれなら0歳になることを検証する。
     *
     * @throws BaseException
     *     利用者の準備または年齢計算に失敗した場合
     */
    @Test
    void calculatesAgeAtBirthdayBoundary() throws BaseException {
        var component = new RegistrationFixture().dashboardUserAccountService;
        var today = LocalDate.of(2026, 5, 4);
        try (var clock = mockStatic(DateTimeUtil.class)) {
            clock.when(DateTimeUtil::getSysDate).thenReturn(today.atStartOfDay());
            assertEquals(25, component.getAge(LocalDate.of(2000, 5, 5)));
            assertEquals(26, component.getAge(LocalDate.of(2000, 5, 4)));
            assertEquals(0, component.getAge(today));
        }
    }

    /**
     * 翌日以降の生年月日は年齢を返さずデータ不正として扱う。
     *
     * @throws BaseException
     *     利用者の準備に失敗した場合
     */
    @Test
    void rejectsFutureBirthDate() throws BaseException {
        var component = new RegistrationFixture().dashboardUserAccountService;
        var today = LocalDate.of(2026, 5, 4);
        try (var clock = mockStatic(DateTimeUtil.class)) {
            clock.when(DateTimeUtil::getSysDate).thenReturn(today.atStartOfDay());
            var error = assertThrows(BusinessException.class,
                    () -> component.getAge(today.plusDays(1)));
            assertEquals(CommonErrorCode.RUNTIME_ERROR, error.getErrorCode());
        }
    }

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
            invocation.<DashboardUserInfo> getArgument(0).setSeqUserId(21L);
            return null;
        }).when(fixture.dashboardUserInfoWriteService).create(any(DashboardUserInfo.class));

        fixture.dashboardUserAccountService.register(user());

        var savedUser = ArgumentCaptor.forClass(DashboardUserInfo.class);
        verify(fixture.dashboardUserInfoWriteService).create(savedUser.capture());
        assertTrue(new PasswordConfig().passwordEncoder()
                .matches("example-password", savedUser.getValue().getPassword()));
        assertTrue(savedUser.getValue().getApiKey().startsWith("hash:"));
        assertEquals(PasswordConfig.NO_EXPIRY, savedUser.getValue().getPasswordExpire());
        assertEquals(1, savedUser.getValue().getGenderType());
        assertFalse(savedUser.getValue().getDeleteFlag());
        var settings = ArgumentCaptor.forClass(HealthInfoFileSetting.class);
        verify(fixture.healthInfoFileSettingWriteService).create(settings.capture());
        assertEquals(21L, settings.getValue().getSeqUserId());
        assertFalse(settings.getValue().getHeaderFlag());
        assertFalse(settings.getValue().getFooterFlag());
        assertFalse(settings.getValue().getMaskFlag());
        assertFalse(settings.getValue().getEnclosureCharFlag());
        var goal = ArgumentCaptor.forClass(UserHealthGoal.class);
        verify(fixture.userHealthGoalWriteService).create(goal.capture());
        assertEquals(21L, goal.getValue().getSeqUserId());
        assertEquals(new BigDecimal("62.5"), goal.getValue().getWeight());
        assertFalse(goal.getValue().getDeleteFlag());
        verify(fixture.TRANSACTION_MANAGER).commit(fixture.TRANSACTION);
        verify(fixture.TRANSACTION_MANAGER, never()).rollback(any());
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
        doThrow(failure).when(fixture.healthInfoFileSettingWriteService).create(any(HealthInfoFileSetting.class));

        var error = assertThrows(BusinessException.class,
                () -> fixture.dashboardUserAccountService.register(user()));

        assertEquals(BusinessErrorCode.USER_REGIST_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
        verify(fixture.TRANSACTION_MANAGER).rollback(fixture.TRANSACTION);
        verify(fixture.TRANSACTION_MANAGER, never()).commit(any());
        verifyNoInteractions(fixture.userHealthGoalWriteService);
    }

    /**
     * コミット時の例外を登録エラーに変換し、完了済みのトランザクションを再度操作しないことを検証する。
     *
     * @throws BaseException
     *     ハッシュ処理のモックを設定できなかった場合
     */
    @Test
    void preservesCommitFailureAsRegistrationError() throws BaseException {
        var fixture = new RegistrationFixture();
        var failure = new TransactionSystemException("commit failed");
        doThrow(failure).when(fixture.TRANSACTION_MANAGER).commit(fixture.TRANSACTION);
        doThrow(new IllegalTransactionStateException("already completed"))
                .when(fixture.TRANSACTION_MANAGER).rollback(fixture.TRANSACTION);

        var error = assertThrows(BusinessException.class,
                () -> fixture.dashboardUserAccountService.register(user()));

        assertEquals(BusinessErrorCode.USER_REGIST_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
        verify(fixture.TRANSACTION_MANAGER, never()).rollback(any());
    }

    /**
     * トランザクション開始に失敗したときは元の例外を返し、書き込みには進まないことを検証する。
     *
     * @throws BaseException
     *     ハッシュ処理のモックを設定できなかった場合
     */
    @Test
    void propagatesTransactionStartFailure() throws BaseException {
        var fixture = new RegistrationFixture();
        var failure = new CannotCreateTransactionException("start failed");
        when(fixture.TRANSACTION_MANAGER.getTransaction(any())).thenThrow(failure);

        assertSame(failure, assertThrows(CannotCreateTransactionException.class,
                () -> fixture.dashboardUserAccountService.register(user())));
        verifyNoInteractions(fixture.dashboardUserInfoWriteService, fixture.healthInfoFileSettingWriteService,
                fixture.userHealthGoalWriteService);
        verify(fixture.TRANSACTION_MANAGER, never()).commit(any());
        verify(fixture.TRANSACTION_MANAGER, never()).rollback(any());
    }

    /**
     * 登録画面の入力を表す合成ユーザを作る。
     *
     * @return 必須の登録項目を設定したDTO
     */
    private DashboardUserDto user() {
        var user = new DashboardUserDto();
        user.setPassword(DashboardUserPassword.registration("example-password", new PasswordConfig().passwordEncoder()));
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
        private DashboardUserAccountService dashboardUserAccountService;
        /** ユーザの新規レコードを受け取るサービス。 */
        private DashboardUserInfoWriteService dashboardUserInfoWriteService = mock(DashboardUserInfoWriteService.class);
        /** ファイル設定を受け取るサービス。 */
        private HealthInfoFileSettingWriteService healthInfoFileSettingWriteService = mock(
                HealthInfoFileSettingWriteService.class);
        /** 健康目標を受け取るサービス。 */
        private UserHealthGoalWriteService userHealthGoalWriteService = mock(
                UserHealthGoalWriteService.class);
        /** 全件の保存を囲むトランザクションを管理するモック。 */
        private final PlatformTransactionManager TRANSACTION_MANAGER = mock(
                PlatformTransactionManager.class);
        /** コミットまたはロールバック対象となるトランザクション。 */
        private final TransactionStatus TRANSACTION = mock(TransactionStatus.class);

        /**
         * DBへの接続を伴わずに登録手続きのトランザクションとハッシュ処理を設定する。
         *
         * @throws BaseException
         *     ハッシュ処理のモックを設定できなかった場合
         */
        public RegistrationFixture() throws BaseException {
            var encoder = mock(HashEncoder.class);
            dashboardUserAccountService = new DashboardUserAccountServiceImpl(encoder,
                    new PasswordConfig().passwordEncoder(), dashboardUserInfoWriteService, null,
                    healthInfoFileSettingWriteService, null, userHealthGoalWriteService, null,
                    new UserWriteTransaction(new TransactionTemplate(TRANSACTION_MANAGER)));
            when(TRANSACTION_MANAGER.getTransaction(any())).thenReturn(TRANSACTION);
            when(encoder.encode(any(String.class), any(String.class)))
                    .thenAnswer(
                            invocation -> "hash:" + invocation.<String> getArgument(1));
        }
    }
}
