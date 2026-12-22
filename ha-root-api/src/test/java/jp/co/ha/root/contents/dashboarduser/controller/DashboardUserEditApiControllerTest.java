package jp.co.ha.root.contents.dashboarduser.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import jp.co.ha.business.dashboarduser.service.impl.DashboardUserEditServiceImpl;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.root.contents.dashboarduser.request.DashboardUserEditApiRequest;
import jp.co.ha.root.contents.dashboarduser.service.impl.DashboardUserEditApiServiceImpl;
import jp.co.ha.root.type.RootApiResult;

/**
 * 一般利用者の更新要求と利用者が存在しない場合の応答を検証する。
 *
 * @version 1.0.0
 */
public class DashboardUserEditApiControllerTest {

    /**
     * URIの一般利用者IDと本文の更新項目を永続化処理に渡す。
     *
     * @throws BaseException
     *     利用者の更新に失敗した場合
     */
    @Test
    void updatesExistingDashboardUserWithRequestData() throws BaseException {
        DashboardUserService dashboardUserService = mock(DashboardUserService.class);
        when(dashboardUserService.findById(42L)).thenReturn(Optional.of(new DashboardUserInfo()));
        DashboardUserEditApiController controller =
                new DashboardUserEditApiController(null, null, new DashboardUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(dashboardUserService)));
        DashboardUserEditApiRequest request = new DashboardUserEditApiRequest();
        request.setMailAddress("fixture@example.test");
        request.setPasswordExpire(LocalDate.of(2027, 1, 1));

        var response = controller.edit(42L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var dashboardUserInfoCaptor = ArgumentCaptor.forClass(DashboardUserInfo.class);
        verify(dashboardUserService).updateSelectiveById(dashboardUserInfoCaptor.capture());
        assertEquals(42L, dashboardUserInfoCaptor.getValue().getSeqUserId());
        assertEquals("fixture@example.test", dashboardUserInfoCaptor.getValue().getMailAddress());
        assertEquals(LocalDate.of(2027, 1, 1), dashboardUserInfoCaptor.getValue().getPasswordExpire());
    }

    /**
     * 存在しない一般利用者IDでは書き込みを発生させず失敗応答を返す。
     *
     * @throws BaseException
     *     利用者の更新に失敗した場合
     */
    @Test
    void rejectsUnregisteredDashboardUser() throws BaseException {
        DashboardUserService dashboardUserService = mock(DashboardUserService.class);
        when(dashboardUserService.findById(42L)).thenReturn(Optional.empty());
        DashboardUserEditApiController controller =
                new DashboardUserEditApiController(null, null, new DashboardUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(dashboardUserService)));

        var response = controller.edit(42L, new DashboardUserEditApiRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(RootApiResult.FAILURE, response.getBody().getRootApiResult());
        assertEquals("user is not found",
                response.getBody().getErrorList().getFirst().getMessage());
        verify(dashboardUserService).findById(42L);
        verifyNoMoreInteractions(dashboardUserService);
    }
}
