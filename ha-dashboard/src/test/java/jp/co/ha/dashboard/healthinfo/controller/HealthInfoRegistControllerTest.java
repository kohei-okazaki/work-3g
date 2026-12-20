package jp.co.ha.dashboard.healthinfo.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.Account;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.business.healthinfo.service.impl.HealthHistoryServiceImpl;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoService;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthHistoryViewServiceImpl;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.User;

/**
 * 健康情報の登録完了画面で、前回情報の有無に応じた体重比較と登録後の通知を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoRegistControllerTest {

    /** 登録リクエストのセッションで使用する利用者 ID */
    private static final Long USER_ID = 1L;
    /** 登録処理と体重比較の両方に渡す今回の計測値 */
    private static final HealthInfoDto INPUT = new HealthInfoDto(
            new BigDecimal("170.0"), new BigDecimal("65.0"));

    /** 登録完了画面の表示を担当する検証対象のコントローラー */
    private HealthInfoRegistController controller;
    /** 前回の未削除データの有無を制御する検索サービスのモック */
    private HealthInfoSearchService searchService;
    /** 計測値の登録、体重比較、通知の呼び出しを確認するサービスのモック */
    private HealthInfoService healthInfoService;
    /** 利用者 ID と入力フォームをセッションに保持するリクエスト */
    private MockHttpServletRequest request;
    /** 登録完了画面に渡された属性を検証するモデル */
    private ExtendedModelMap model;
    /** 登録前の入力値と登録後の計算結果を保持するセッション内のフォーム */
    private HealthInfoForm sessionForm;
    /** 登録結果の画面反映と通知処理の引数を確認するための応答 */
    private HealthInfoRegistApiResponse response;

    /**
     * 計測値を入力済みのセッションと、登録成功を返すサービスを各テスト用に用意する。
     *
     * @throws BaseException
     *     登録サービスのモックの準備中に例外が発生した場合
     */
    @BeforeEach
    void setUp() throws BaseException {
        searchService = mock(HealthInfoSearchService.class);
        healthInfoService = mock(HealthInfoService.class);
        controller =
                new HealthInfoRegistController(healthInfoService, null, null, new SessionComponent(),
                        instantiateClass(getResolvableConstructor(HealthHistoryViewServiceImpl.class),
                                new HealthHistoryServiceImpl(searchService, null), healthInfoService));

        request = new MockHttpServletRequest();
        model = new ExtendedModelMap();
        sessionForm = new HealthInfoForm();
        sessionForm.setHeight(INPUT.height());
        sessionForm.setWeight(INPUT.weight());
        var account = new User();
        account.setSeqUserId(USER_ID);
        var principal = new DashboardAuthInfo(account, 1L);
        request.setUserPrincipal(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities()));
        request.getSession().setAttribute("healthInfoForm", sessionForm);

        HealthInfoRegistApiResponse.HealthInfo registered = new HealthInfoRegistApiResponse.HealthInfo();
        registered.setSeqHealthInfoId(101L);
        registered.setHeight(INPUT.height());
        registered.setWeight(INPUT.weight());
        registered.setBmi(new BigDecimal("22.5"));
        registered.setStandardWeight(new BigDecimal("63.6"));
        response = new HealthInfoRegistApiResponse();
        var owner = new Account();
        owner.setSeqUserId(USER_ID);
        response.setAccount(owner);
        response.setHealthInfo(registered);
        when(healthInfoService.regist(INPUT, USER_ID)).thenReturn(response);
    }

    /**
     * 未削除の前回情報がなければ初回登録として扱い、比較をせず登録と通知を行うことを確認する。
     *
     * @throws BaseException
     *     健康情報の登録完了処理に失敗した場合
     */
    @Test
    void completesWithoutComparisonWhenThereIsNoUndeletedPreviousHealthInfo()
            throws BaseException {
        // 削除済みの健康情報しかない場合も、未削除の前回情報は取得されない。
        when(searchService.findLatestBySeqUserId(USER_ID)).thenReturn(Optional.empty());

        String view = controller.complete(model, new HealthInfoForm(), request);

        assertAll(
                () -> assertEquals("healthinfo/complete", view),
                () -> assertEquals(true, model.get("isFirstReg")),
                () -> assertSame(sessionForm, model.get("healthInfo")),
                () -> assertEquals(101L, sessionForm.getSeqHealthInfoId()),
                () -> assertEquals(new BigDecimal("22.5"), sessionForm.getBmi()),
                () -> assertSame(sessionForm, request.getSession().getAttribute("healthInfoForm")));
        verify(searchService).findLatestBySeqUserId(USER_ID);
        verifyNoMoreInteractions(searchService);
        verify(healthInfoService, never()).addModel(any(), any(), any());
        verify(healthInfoService).regist(INPUT, USER_ID);
        verify(healthInfoService).sendHealthInfoMail(response);
    }

    /**
     * 未削除の前回情報がある場合は、体重を比較してから登録し、登録結果を通知することを確認する。
     *
     * @throws BaseException
     *     健康情報の登録完了処理に失敗した場合
     */
    @Test
    void comparesWithUndeletedPreviousHealthInfoBeforeRegistering() throws BaseException {
        HealthInfo previous = new HealthInfo();
        previous.setSeqHealthInfoId(77L);
        previous.setSeqUserId(USER_ID);
        previous.setWeight(new BigDecimal("67.0"));
        previous.setDeleteFlag(false);
        when(searchService.findLatestBySeqUserId(USER_ID)).thenReturn(Optional.of(previous));

        String view = controller.complete(model, new HealthInfoForm(), request);

        assertAll(
                () -> assertEquals("healthinfo/complete", view),
                () -> assertEquals(false, model.get("isFirstReg")),
                () -> assertSame(sessionForm, model.get("healthInfo")),
                () -> assertEquals(101L, sessionForm.getSeqHealthInfoId()));
        InOrder order = inOrder(searchService, healthInfoService);
        order.verify(searchService).findLatestBySeqUserId(USER_ID);
        order.verify(healthInfoService).addModel(same(model), eq(INPUT), same(previous));
        order.verify(healthInfoService).regist(INPUT, USER_ID);
        order.verify(healthInfoService).sendHealthInfoMail(response);
        verifyNoMoreInteractions(searchService);
    }

    /**
     * 登録応答の所有者が本人と異なる場合はメールを送らず、出力対象にも設定しない。
     *
     * @throws BaseException
     *     検証対象の呼び出しに失敗した場合
     */
    @Test
    void rejectsAnotherOwnerBeforeNotification() throws BaseException {
        response.getAccount().setSeqUserId(USER_ID + 1);
        var model = new ExtendedModelMap();
        assertThrows(BaseException.class, () -> controller.complete(model, new HealthInfoForm(), request));
        verify(healthInfoService, never()).sendHealthInfoMail(any());
        assertNull(sessionForm.getSeqHealthInfoId());
        assertFalse(model.containsAttribute("healthInfo"));
    }

    /** 確認済みフォームのない確定リクエストでは検索も登録もしない。 */
    @Test
    void rejectsCompletionWithoutConfirmation() {
        request.getSession().removeAttribute("healthInfoForm");
        var error = assertThrows(BusinessException.class,
                () -> controller.complete(model, sessionForm, request));
        assertEquals(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, error.getErrorCode());
        verifyNoInteractions(searchService, healthInfoService);
    }

    /**
     * API失敗時または所有者を照合できない応答では通知も出力IDの保存も行わない。
     *
     * @param failed
     *     APIが失敗応答を返した場合はtrue
     * @throws BaseException
     *     通知先の検証に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void rejectsFailedOrOwnerlessResponse(boolean failed) throws BaseException {
        if (failed) {
            response.setResultType(ResultType.FAILURE);
        } else {
            response.setAccount(null);
        }
        var error = assertThrows(BusinessException.class,
                () -> controller.complete(model, new HealthInfoForm(), request));
        assertEquals(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, error.getErrorCode());
        verify(healthInfoService, never()).sendHealthInfoMail(any());
        assertNull(sessionForm.getSeqHealthInfoId());
        assertFalse(model.containsAttribute("healthInfo"));
    }
}
