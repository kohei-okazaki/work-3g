package jp.co.ha.root.contents.appuser.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import jp.co.ha.business.appuser.service.impl.DashboardUserEditServiceImpl;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.root.contents.appuser.request.AppUserEditApiRequest;
import jp.co.ha.root.contents.appuser.service.impl.AppUserEditApiServiceImpl;
import jp.co.ha.root.type.RootApiResult;

/**
 * アプリ利用者の更新要求と利用者が存在しない場合の応答を検証する。
 *
 * @version 1.0.0
 */
public class AppUserEditApiControllerTest {

    /**
     * URIのユーザIDと本文の更新項目を永続化処理に渡す。
     *
     * @throws BaseException
     *     利用者の更新に失敗した場合
     */
    @Test
    void updatesExistingUserWithRequestData() throws BaseException {
        DashboardUserAccountService users = mock(DashboardUserAccountService.class);
        when(users.findById(42L)).thenReturn(Optional.of(new DashboardUserInfo()));
        AppUserEditApiController controller =
                new AppUserEditApiController(null, null, new AppUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(users)));
        AppUserEditApiRequest request = new AppUserEditApiRequest();
        request.setMailAddress("fixture@example.test");
        request.setPasswordExpire(LocalDate.of(2027, 1, 1));

        var response = controller.edit(42L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var updated = ArgumentCaptor.forClass(DashboardUserInfo.class);
        verify(users).updateSelectiveById(updated.capture());
        assertEquals(42L, updated.getValue().getSeqUserId());
        assertEquals("fixture@example.test", updated.getValue().getMailAddress());
        assertEquals(LocalDate.of(2027, 1, 1), updated.getValue().getPasswordExpire());
    }

    /**
     * 存在しないユーザIDでは書き込みを発生させず失敗応答を返す。
     *
     * @throws BaseException
     *     利用者の更新に失敗した場合
     */
    @Test
    void rejectsUnregisteredUser() throws BaseException {
        DashboardUserAccountService users = mock(DashboardUserAccountService.class);
        when(users.findById(42L)).thenReturn(Optional.empty());
        AppUserEditApiController controller =
                new AppUserEditApiController(null, null, new AppUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(users)));

        var response = controller.edit(42L, new AppUserEditApiRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(RootApiResult.FAILURE, response.getBody().getRootApiResult());
        assertEquals("user is not found",
                response.getBody().getErrorList().getFirst().getMessage());
        verify(users).findById(42L);
        verifyNoMoreInteractions(users);
    }
}
