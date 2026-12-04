package jp.co.ha.root.contents.user.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.TransactionStatus;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.create.RootLoginInfoCreateService;
import jp.co.ha.business.db.crud.create.RootUserRoleDetailMtCreateService;
import jp.co.ha.business.db.crud.create.RootUserRoleMngMtCreateService;
import jp.co.ha.business.db.crud.delete.RootUserRoleDetailMtDeleteService;
import jp.co.ha.business.db.crud.read.RootLoginInfoSearchService;
import jp.co.ha.business.db.crud.read.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.update.RootLoginInfoUpdateService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;
import jp.co.ha.db.entity.custom.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;
import jp.co.ha.root.contents.user.request.UserRetrieveApiRequest;
import jp.co.ha.root.type.RootApiResult;
import jp.co.ha.root.type.RootRoleType;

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
        CompositeRootUserInfo firstRole = new CompositeRootUserInfo();
        firstRole.setDeleteFlag(false);
        firstRole.setRole("01");
        firstRole.setRoleName("閲覧");
        firstRole.setRemarks("fixture");
        CompositeRootUserInfo secondRole = new CompositeRootUserInfo();
        secondRole.setRole("02");
        secondRole.setRoleName("登録");
        when(search.findCompositeUserById(42L)).thenReturn(List.of(firstRole, secondRole));
        UserRetrieveController controller = new UserRetrieveController();
        ReflectionTestUtils.setField(controller, "searchService", search);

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
     *
     * @throws BaseException
     *     管理者登録に失敗した場合
     */
    @Test
    void rejectsPasswordMismatchBeforeOpeningTransaction() throws BaseException {
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        UserEntryApiController controller = new UserEntryApiController();
        ReflectionTestUtils.setField(controller, "transactionManager", transactions);
        UserEntryApiRequest request = new UserEntryApiRequest();
        request.setPassword("example");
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
    void rejectsInvalidPasswordExpiryBeforeOpeningTransaction(String expiration, String message)
            throws Exception {
        var transactions = mock(PlatformTransactionManager.class);
        var search = mock(RootLoginInfoSearchService.class);
        var update = mock(RootLoginInfoUpdateService.class);
        var controller = new UserEditApiController();
        ReflectionTestUtils.setField(controller, "transactionManager", transactions);
        ReflectionTestUtils.setField(controller, "rootLoginInfoSearchService", search);
        ReflectionTestUtils.setField(controller, "rootLoginInfoUpdateService", update);
        ReflectionTestUtils.setField(controller, "slack", mock(SlackApiComponent.class));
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
     *
     * @throws BaseException
     *     パスワードのハッシュ化または管理者登録に失敗した場合
     */
    @Test
    void createsActiveUserWithReferenceRole() throws BaseException {
        RootRoleMtSearchService roles = mock(RootRoleMtSearchService.class);
        RootRoleMt ref = new RootRoleMt();
        ref.setSeqRootRoleMtId(5L);
        when(roles.findByRoles(List.of("01"))).thenReturn(List.of(ref));
        RootUserRoleMngMtCreateService roleGroup = mock(RootUserRoleMngMtCreateService.class);
        doAnswer(invocation -> {
            RootUserRoleMngMt entity = invocation.getArgument(0);
            entity.setSeqRootUserRoleMngMtId(72L);
            return null;
        }).when(roleGroup).create(any(RootUserRoleMngMt.class));
        RootUserRoleDetailMtCreateService roleAssignment = mock(
                RootUserRoleDetailMtCreateService.class);
        RootLoginInfoCreateService create = mock(RootLoginInfoCreateService.class);
        doAnswer(invocation -> {
            RootLoginInfo entity = invocation.getArgument(0);
            entity.setSeqRootLoginInfoId(42L);
            return null;
        }).when(create).create(any(RootLoginInfo.class));
        HashEncoder encoder = mock(HashEncoder.class);
        when(encoder.encode("example", "")).thenReturn("password-hash");
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        var definition = new DefaultTransactionDefinition();
        TransactionStatus tx = mock(TransactionStatus.class);
        when(transactions.getTransaction(definition)).thenReturn(tx);
        UserEntryApiController controller = new UserEntryApiController();
        ReflectionTestUtils.setField(controller, "rootRoleMtSearchService", roles);
        ReflectionTestUtils.setField(controller, "rootUserRoleMngMtCreateService", roleGroup);
        ReflectionTestUtils.setField(controller, "rootUserRoleDetailMtCreateService", roleAssignment);
        ReflectionTestUtils.setField(controller, "createService", create);
        ReflectionTestUtils.setField(controller, "hashEncoder", encoder);
        ReflectionTestUtils.setField(controller, "transactionManager", transactions);
        ReflectionTestUtils.setField(controller, "defaultTransactionDefinition", definition);
        ReflectionTestUtils.setField(controller, "slack", mock(SlackApiComponent.class));
        UserEntryApiRequest request = new UserEntryApiRequest();
        request.setPassword("example");
        request.setConfPassword("example");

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
     *
     * @throws BaseException
     *     管理者更新データの確認に失敗した場合
     */
    @Test
    void updatesRolesAndKeepsOmittedPassword() throws BaseException {
        RootLoginInfoSearchService search = mock(RootLoginInfoSearchService.class);
        CompositeRootUserInfo current = new CompositeRootUserInfo();
        current.setSeqRootLoginInfoId(42L);
        current.setSeqRootUserRoleMngMtId(72L);
        when(search.findCompositeUserById(42L)).thenReturn(List.of(current));
        RootUserRoleDetailMtDeleteService remove = mock(RootUserRoleDetailMtDeleteService.class);
        RootUserRoleDetailMtCreateService assign = mock(RootUserRoleDetailMtCreateService.class);
        RootRoleMtSearchService roles = mock(RootRoleMtSearchService.class);
        RootRoleMt role = new RootRoleMt();
        role.setSeqRootRoleMtId(5L);
        when(roles.findByRoles(List.of("01"))).thenReturn(List.of(role));
        RootLoginInfoUpdateService update = mock(RootLoginInfoUpdateService.class);
        HashEncoder encoder = mock(HashEncoder.class);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        var definition = new DefaultTransactionDefinition();
        TransactionStatus tx = mock(TransactionStatus.class);
        when(transactions.getTransaction(definition)).thenReturn(tx);
        UserEditApiController controller = new UserEditApiController();
        ReflectionTestUtils.setField(controller, "rootLoginInfoSearchService", search);
        ReflectionTestUtils.setField(controller, "rootUserRoleDetailMtDeleteService", remove);
        ReflectionTestUtils.setField(controller, "rootUserRoleDetailMtCreateService", assign);
        ReflectionTestUtils.setField(controller, "rootRoleMtSearchService", roles);
        ReflectionTestUtils.setField(controller, "rootLoginInfoUpdateService", update);
        ReflectionTestUtils.setField(controller, "hashEncoder", encoder);
        ReflectionTestUtils.setField(controller, "transactionManager", transactions);
        ReflectionTestUtils.setField(controller, "defaultTransactionDefinition", definition);
        ReflectionTestUtils.setField(controller, "slack", mock(SlackApiComponent.class));
        UserEditApiRequest request = new UserEditApiRequest();
        request.setRoles(List.of(RootRoleType.REF));
        request.setPasswordExpire(LocalDate.of(2027, 1, 1));
        request.setRemarks("更新");

        var response = controller.edit(42L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var replacement = ArgumentCaptor.forClass(RootUserRoleDetailMt.class);
        var persisted = ArgumentCaptor.forClass(RootLoginInfo.class);
        var actions = inOrder(remove, assign, update, transactions);
        actions.verify(remove).deleteByUser(72L);
        actions.verify(assign).create(replacement.capture());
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
        CompositeRootUserInfo current = new CompositeRootUserInfo();
        current.setSeqRootUserRoleMngMtId(72L);
        when(search.findCompositeUserById(42L)).thenReturn(List.of(current));
        RootUserRoleDetailMtDeleteService remove = mock(RootUserRoleDetailMtDeleteService.class);
        IllegalStateException failure = new IllegalStateException("role update failed");
        doThrow(failure).when(remove).deleteByUser(72L);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        var definition = new DefaultTransactionDefinition();
        TransactionStatus tx = mock(TransactionStatus.class);
        when(transactions.getTransaction(definition)).thenReturn(tx);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        UserEditApiController controller = new UserEditApiController();
        ReflectionTestUtils.setField(controller, "rootLoginInfoSearchService", search);
        ReflectionTestUtils.setField(controller, "rootUserRoleDetailMtDeleteService", remove);
        ReflectionTestUtils.setField(controller, "transactionManager", transactions);
        ReflectionTestUtils.setField(controller, "defaultTransactionDefinition", definition);
        ReflectionTestUtils.setField(controller, "slack", slack);

        var response = controller.edit(42L, new UserEditApiRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("data update error", response.getBody().getErrorList().getFirst().getMessage());
        verify(transactions).rollback(tx);
        verify(transactions, never()).commit(tx);
        verify(slack).sendError(ContentType.ROOT, failure);
    }
}
