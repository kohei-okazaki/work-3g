package jp.co.ha.business.user.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.db.crud.RootLoginInfoSearchService;
import jp.co.ha.business.db.crud.RootLoginInfoWriteService;
import jp.co.ha.business.db.crud.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.RootUserRoleDetailMtWriteService;
import jp.co.ha.business.db.crud.RootUserRoleMngMtCreateService;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.tools.service.RoleCatalogService;
import jp.co.ha.business.user.exception.InvalidRootUserInput;
import jp.co.ha.business.user.type.RootRoleType;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;

/**
 * 管理者の権限とログイン情報の原子性の回帰テスト。
 *
 * @version 1.0.0
 */
public class RootUserWriteTest {

    /**
     * 確認値が一致した場合のみ照会権限を登録する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void createsReadOnlyAdministrator() throws Exception {
        var roles = mock(RootRoleMtSearchService.class);
        var groups = mock(RootUserRoleMngMtCreateService.class);
        var details = mock(RootUserRoleDetailMtWriteService.class);
        var rootLoginInfoWriteService = mock(RootLoginInfoWriteService.class);
        var encoder = mock(PasswordEncoder.class);
        var manager = mock(PlatformTransactionManager.class);
        var status = mock(TransactionStatus.class);
        var service = new RootUserRegistrationService(roles, groups, details, rootLoginInfoWriteService,
                encoder, new UserWriteTransaction(new TransactionTemplate(manager)));
        assertThrows(InvalidRootUserInput.class, () -> service.register("a", "b"));
        assertThrows(InvalidRootUserInput.class, () -> service.register("a".repeat(73), "b"));
        verifyNoInteractions(manager, groups, details, rootLoginInfoWriteService);
        var role = new RootRoleMt();
        role.setSeqRootRoleMtId(5L);
        when(roles.findByRoles(List.of("01"))).thenReturn(List.of(role));
        when(manager.getTransaction(any())).thenReturn(status);
        when(encoder.encode("administrator-fixture")).thenReturn("encoded");
        doAnswer(call -> {
            call.getArgument(0, RootUserRoleMngMt.class).setSeqRootUserRoleMngMtId(7L);
            return null;
        }).when(groups).create(any());
        doAnswer(call -> {
            call.getArgument(0, RootLoginInfo.class).setSeqRootLoginInfoId(8L);
            return null;
        }).when(rootLoginInfoWriteService).create(any());
        assertEquals(8L, service.register("administrator-fixture", "administrator-fixture"));
        var order = inOrder(groups, details, rootLoginInfoWriteService, manager);
        order.verify(groups).create(any());
        order.verify(details).create(argThat(row -> row.getSeqRootRoleMtId() == 5L
                && row.getSeqRootUserRoleMngMtId() == 7L));
        order.verify(rootLoginInfoWriteService).create(argThat(row -> row.getSeqRootUserRoleMngMtId() == 7L
                && "encoded".equals(row.getPassword()) && !row.getDeleteFlag()));
        order.verify(manager).commit(status);
    }

    /**
     * ログイン情報の更新失敗時に権限の変更をロールバックする。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void rollsBackRoleReplacement() throws Exception {
        var search = mock(RootLoginInfoSearchService.class);
        var update = mock(RootLoginInfoWriteService.class);
        var remove = mock(RootUserRoleDetailMtWriteService.class);
        var roles = mock(RootRoleMtSearchService.class);
        var encoder = mock(PasswordEncoder.class);
        var manager = mock(PlatformTransactionManager.class);
        var status = mock(TransactionStatus.class);
        var service =
                new RootUserUpdateService(search, update, remove, roles, encoder,
                        new UserWriteTransaction(new TransactionTemplate(manager)));
        var changes = new RootLoginInfo();
        changes.setPassword("a".repeat(73));
        assertThrows(InvalidRootUserInput.class, () -> service.update(1L, changes, List.of(), "old"));
        verifyNoInteractions(search, manager);
        changes.setPassword("administrator-fixture");
        assertThrows(InvalidRootUserInput.class, () -> service.update(1L, changes, List.of(), "old"));
        verifyNoInteractions(manager);
        when(search.findWithRolesById(1L)).thenReturn(List.of(new CompositeRootUserInfo(
                1L, 2L, 3L, false, "stored", null, null, "01", "照会", null, null)));
        assertThrows(InvalidRootUserInput.class, () -> service.update(1L, changes, List.of(), "wrong"));
        assertThrows(InvalidRootUserInput.class, () -> service.update(1L, changes, List.of(), null));
        verifyNoInteractions(manager, remove, update);
        when(encoder.matches("old", "stored")).thenReturn(true);
        var role = new RootRoleMt();
        role.setSeqRootRoleMtId(7L);
        when(roles.findByRoles(List.of("02"))).thenReturn(List.of(role));
        when(manager.getTransaction(any())).thenReturn(status);
        when(encoder.encode("administrator-fixture")).thenReturn("encoded");
        var cause = new IllegalStateException();
        doThrow(cause).when(update).update(any());
        var failure = assertThrows(UserWriteTransaction.WriteFailure.class,
                () -> service.update(1L, changes, List.of(RootRoleType.ENTRY), "old"));
        assertSame(cause, failure.getCause());
        assertSame(BusinessErrorCode.USER_WRITE_ERROR, failure.getErrorCode());
        assertEquals("ユーザ情報の保存に失敗しました", failure.getDetail());
        var order = inOrder(remove, update, manager);
        order.verify(remove).deleteByRoleManagementId(2L);
        order.verify(remove).create(argThat(row -> row.getSeqRootRoleMtId() == 7L));
        order.verify(update).update(argThat(row -> "encoded".equals(row.getPassword())));
        order.verify(manager).rollback(status);
        verify(manager, never()).commit(any());
    }

    /** パスワード未指定の権限変更では現パスワードの照合・保存を行わない。 */
    @Test
    void preservesPasswordWhenOmitted() {
        var search = mock(RootLoginInfoSearchService.class);
        var update = mock(RootLoginInfoWriteService.class);
        var encoder = mock(PasswordEncoder.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(search.findWithRolesById(1L)).thenReturn(List.of(new CompositeRootUserInfo(
                1L, 2L, 3L, false, "stored", null, null, "01", "照会", null, null)));
        var service = new RootUserUpdateService(search, update, mock(RootUserRoleDetailMtWriteService.class),
                mock(RootRoleMtSearchService.class), encoder, new UserWriteTransaction(new TransactionTemplate(manager)));
        for (String value : new String[] { null, "" }) {
            var changes = new RootLoginInfo();
            changes.setPassword(value);
            service.update(1L, changes, List.of(RootRoleType.ENTRY), null);
        }
        verify(update, times(2)).update(argThat(row -> row.getPassword() == null));
        verifyNoInteractions(encoder);
    }

    /**
     * 管理者検索では未対応のパスワード形式を認証に使わない。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void checksLoginAndRoleQueries() throws Exception {
        var search = mock(RootLoginInfoSearchService.class);
        var service = new RootUserQueryService(search);
        var rootLoginInfo = new RootLoginInfo();
        rootLoginInfo.setPassword("unsupported");
        when(search.findById(1L)).thenReturn(Optional.of(rootLoginInfo));
        assertTrue(service.findById(1L).isEmpty());
        assertTrue(service.findWithRolesById(2L).isEmpty());
        verify(search).findWithRolesById(2L);
        var roles = mock(RootRoleMtSearchService.class);
        new RoleCatalogService(roles).findAll();
        verify(roles).findAll();
    }

}
