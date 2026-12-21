package jp.co.ha.root.contents.user.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.db.crud.RootLoginInfoSearchService;
import jp.co.ha.business.db.crud.RootLoginInfoWriteService;
import jp.co.ha.business.db.crud.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.RootUserRoleDetailMtWriteService;
import jp.co.ha.business.db.crud.RootUserRoleMngMtCreateService;
import jp.co.ha.business.user.service.impl.RootUserQueryServiceImpl;
import jp.co.ha.business.user.service.impl.RootUserRegistrationServiceImpl;
import jp.co.ha.business.user.service.impl.RootUserUpdateServiceImpl;
import jp.co.ha.business.user.type.RootRoleType;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;
import jp.co.ha.root.contents.user.request.UserRetrieveApiRequest;
import jp.co.ha.root.contents.user.service.impl.RootUserEntryApiServiceImpl;
import jp.co.ha.root.contents.user.service.impl.RootUserEditApiServiceImpl;
import jp.co.ha.root.contents.user.service.impl.RootUserRetrieveServiceImpl;
import jp.co.ha.root.type.RootApiResult;

/**
 * 管理者アカウントの取得、登録、編集とトランザクション境界を検証する。
 *
 * @version 1.0.0
 */
public class RootUserApiTest {

    /**
     * 同一管理者の複数のロールをまとめて返す。
     */
    @Test
    void retrievesUserWithAllRoles() {
        RootLoginInfoSearchService search = mock(RootLoginInfoSearchService.class);
        CompositeRootUserInfo firstRole = new CompositeRootUserInfo(null, null, null, false, null, null,
                "fixture", "01", "閲覧", null, null);
        CompositeRootUserInfo secondRole = new CompositeRootUserInfo(null, null, null, null, null, null,
                null, "02", "登録", null, null);
        when(search.findWithRolesById(42L))
                .thenReturn(List.of(firstRole, secondRole));
        RootUserRetrieveController controller =
                new RootUserRetrieveController(null, null, new RootUserRetrieveServiceImpl(
                        new RootUserQueryServiceImpl(search)));

        var response = controller.retrieve(new UserRetrieveApiRequest(), 42L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        var body = response.getBody();
        assertEquals(RootApiResult.SUCCESS, body.getRootApiResult());
        assertEquals(42L, body.getSeqLoginId());
        assertEquals("0", body.getDeleteFlag());
        assertEquals("fixture", body.getRemarks());
        assertEquals("01", body.getRoles().getFirst().getValue());
        assertEquals("登録", body.getRoles().getLast().getLabel());
    }

    /**
     * 確認パスワードが異なるときはトランザクションを開始する前に失敗を返す。
     */
    @Test
    void rejectsPasswordMismatchBeforeOpeningTransaction() {
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        RootUserEntryApiController controller =
                new RootUserEntryApiController(null, null, new RootUserEntryApiServiceImpl(
                        instantiateClass(
                                getResolvableConstructor(RootUserRegistrationServiceImpl.class),
                                null, null, null, null, null, new UserWriteTransaction(new TransactionTemplate(transactions)))));
        UserEntryApiRequest request = new UserEntryApiRequest();
        request.setPassword("example-fixture-pass");
        request.setConfPassword("different");

        var response = controller.entry(request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(RootApiResult.FAILURE, response.getBody().getRootApiResult());
        assertEquals("password and conf_password is not match",
                response.getBody().getErrorList().getFirst().getMessage());
        verifyNoInteractions(transactions);
    }

    /**
     * 日付の書式違反や過去の有効期限を受け付けず、管理者情報の更新を開始しない。
     *
     * @param expiration
     *     JSONで送るパスワード有効期限
     * @param message
     *     エラー配列で返す検証メッセージ
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({
            "2099-01-01, date format error. Please use yyyy/MM/dd.",
            "2000/01/01, password_expire is must be future"
    })
    void rejectsInvalidPasswordExpiryBeforeOpeningTransaction(String expiration,
            String message)
            throws Exception {
        var transactions = mock(PlatformTransactionManager.class);
        var search = mock(RootLoginInfoSearchService.class);
        var update = mock(RootLoginInfoWriteService.class);
        var controller =
                new RootUserEditApiController(null, mock(SlackApiComponent.class),
                        new RootUserEditApiServiceImpl(
                                instantiateClass(
                                        getResolvableConstructor(RootUserUpdateServiceImpl.class),
                                search, update, null, null, null, new UserWriteTransaction(new TransactionTemplate(transactions)))));
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(put("/api/root/user/42")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"roles":["01"],"delete_flag":false,"password_expire":"%s"}
                        """.formatted(expiration)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result").value("1"))
                .andExpect(jsonPath("$.errors[0].message").value(message));

        verifyNoInteractions(transactions, search, update);
    }

    /**
     * 新規管理者を閲覧ロールとハッシュ済みパスワードで登録してコミットする。
     */
    @Test
    void createsActiveUserWithReferenceRole() {
        RootRoleMtSearchService roles = mock(RootRoleMtSearchService.class);
        RootRoleMt ref = new RootRoleMt();
        ref.setSeqRootRoleMtId(5L);
        when(roles.findByRoles(List.of("01"))).thenReturn(List.of(ref));
        RootUserRoleMngMtCreateService roleGroup = mock(
                RootUserRoleMngMtCreateService.class);
        doAnswer(invocation -> {
            RootUserRoleMngMt entity = invocation.getArgument(0);
            entity.setSeqRootUserRoleMngMtId(72L);
            return null;
        }).when(roleGroup).create(any(RootUserRoleMngMt.class));
        RootUserRoleDetailMtWriteService roleAssignment = mock(
                RootUserRoleDetailMtWriteService.class);
        RootLoginInfoWriteService create = mock(RootLoginInfoWriteService.class);
        doAnswer(invocation -> {
            RootLoginInfo entity = invocation.getArgument(0);
            entity.setSeqRootLoginInfoId(42L);
            return null;
        }).when(create).create(any(RootLoginInfo.class));
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode("example-fixture-pass")).thenReturn("password-hash");
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        TransactionStatus tx = mock(TransactionStatus.class);
        when(transactions.getTransaction(any())).thenReturn(tx);
        RootUserEntryApiController controller =
                new RootUserEntryApiController(null, mock(SlackApiComponent.class),
                        new RootUserEntryApiServiceImpl(
                                instantiateClass(
                                        getResolvableConstructor(RootUserRegistrationServiceImpl.class),
                                roles, roleGroup, roleAssignment, create, encoder, new UserWriteTransaction(new TransactionTemplate(transactions)))));
        UserEntryApiRequest request = new UserEntryApiRequest();
        request.setPassword("example-fixture-pass");
        request.setConfPassword("example-fixture-pass");

        var response = controller.entry(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        assertEquals(42L, response.getBody().getSeqLoginId());
        var assigned = ArgumentCaptor.forClass(RootUserRoleDetailMt.class);
        var persisted = ArgumentCaptor.forClass(RootLoginInfo.class);
        var actions = inOrder(roleGroup, roleAssignment, create, transactions);
        actions.verify(roleGroup).create(any(RootUserRoleMngMt.class));
        actions.verify(roleAssignment).create(assigned.capture());
        actions.verify(create).create(persisted.capture());
        actions.verify(transactions).commit(tx);
        assertEquals(72L, assigned.getValue().getSeqRootUserRoleMngMtId());
        assertEquals(5L, assigned.getValue().getSeqRootRoleMtId());
        assertEquals(72L, persisted.getValue().getSeqRootUserRoleMngMtId());
        assertEquals("password-hash", persisted.getValue().getPassword());
        assertFalse(persisted.getValue().getDeleteFlag());
    }

    /**
     * 管理者の更新時にロールを書き換え、パスワード省略時はパスワード変更を要求しない。
     */
    @Test
    void updatesRolesAndKeepsOmittedPassword() {
        RootLoginInfoSearchService search = mock(RootLoginInfoSearchService.class);
        CompositeRootUserInfo current = new CompositeRootUserInfo(42L, 72L, null, null, null, null, null,
                null, null, null, null);
        when(search.findWithRolesById(42L)).thenReturn(List.of(current));
        RootUserRoleDetailMtWriteService remove = mock(
                RootUserRoleDetailMtWriteService.class);
        RootRoleMtSearchService roles = mock(RootRoleMtSearchService.class);
        RootRoleMt role = new RootRoleMt();
        role.setSeqRootRoleMtId(5L);
        when(roles.findByRoles(List.of("01"))).thenReturn(List.of(role));
        RootLoginInfoWriteService update = mock(RootLoginInfoWriteService.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        TransactionStatus tx = mock(TransactionStatus.class);
        when(transactions.getTransaction(any())).thenReturn(tx);
        RootUserEditApiController controller =
                new RootUserEditApiController(null, mock(SlackApiComponent.class),
                        new RootUserEditApiServiceImpl(
                                instantiateClass(
                                        getResolvableConstructor(RootUserUpdateServiceImpl.class),
                                search, update, remove, roles, encoder, new UserWriteTransaction(new TransactionTemplate(transactions)))));
        UserEditApiRequest request = new UserEditApiRequest();
        request.setRoles(List.of(RootRoleType.REF));
        request.setPasswordExpire(LocalDate.of(2027, 1, 1));
        request.setRemarks("更新");

        var response = controller.edit(42L, request, () -> "42");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var replacement = ArgumentCaptor.forClass(RootUserRoleDetailMt.class);
        var persisted = ArgumentCaptor.forClass(RootLoginInfo.class);
        var actions = inOrder(remove, update, transactions);
        actions.verify(remove).deleteByRoleManagementId(72L);
        actions.verify(remove).create(replacement.capture());
        actions.verify(update).update(persisted.capture());
        actions.verify(transactions).commit(tx);
        assertEquals(72L, replacement.getValue().getSeqRootUserRoleMngMtId());
        assertEquals(5L, replacement.getValue().getSeqRootRoleMtId());
        assertEquals(42L, persisted.getValue().getSeqRootLoginInfoId());
        assertEquals(LocalDate.of(2027, 1, 1), persisted.getValue().getPasswordExpire());
        assertEquals("更新", persisted.getValue().getRemarks());
        assertNull(persisted.getValue().getPassword());
        verifyNoInteractions(encoder);
    }

    /**
     * ロール更新中に失敗したときは、変更をロールバックしてSlack通知とエラー応答を返す。
     */
    @Test
    void rollsBackAfterRoleUpdateFailure() {
        RootLoginInfoSearchService search = mock(RootLoginInfoSearchService.class);
        CompositeRootUserInfo current = new CompositeRootUserInfo(null, 72L, null, null, null, null, null,
                null, null, null, null);
        when(search.findWithRolesById(42L)).thenReturn(List.of(current));
        RootUserRoleDetailMtWriteService remove = mock(
                RootUserRoleDetailMtWriteService.class);
        IllegalStateException failure = new IllegalStateException("role update failed");
        doThrow(failure).when(remove).deleteByRoleManagementId(72L);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        TransactionStatus tx = mock(TransactionStatus.class);
        when(transactions.getTransaction(any())).thenReturn(tx);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        RootUserEditApiController controller =
                new RootUserEditApiController(null, slack, new RootUserEditApiServiceImpl(
                        instantiateClass(getResolvableConstructor(RootUserUpdateServiceImpl.class),
                                search, null, remove, null, null, new UserWriteTransaction(new TransactionTemplate(transactions)))));

        var response = controller.edit(42L, new UserEditApiRequest(), () -> "42");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("data update error",
                response.getBody().getErrorList().getFirst().getMessage());
        var actions = inOrder(transactions, slack);
        actions.verify(transactions).rollback(tx);
        actions.verify(slack).sendError(ContentType.ROOT, failure);
        verify(transactions, never()).commit(tx);
    }
}
