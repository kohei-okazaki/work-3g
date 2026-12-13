package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

import jp.co.ha.business.component.annotation.MultiSubmitToken;
import jp.co.ha.business.component.annotation.NonAuth;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;
import jp.co.ha.common.system.SessionComponent;

/**
 * ダッシュボードで多重送信を防止するためのセッショントークンの発行と消費を検証する。
 *
 * @version 1.0.0
 */
public class DashboardAuthInterceptorTest {

    /**
     * セッションに空文字のトークンが残っていても確定処理は実行させない。
     *
     * @throws Exception
     *     ハンドラーの準備に失敗した場合
     */
    @Test
    void rejectsEmptySessionToken() throws Exception {
        var interceptor = new DashboardAuthInterceptor(new SessionComponent(), mock(HashEncoder.class));
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(MultiSubmitToken.TOKEN_NAME, "");
        var submit = new HandlerMethod(new TokenHandlers(), TokenHandlers.class.getMethod("submit"));
        var error = assertThrows(SystemException.class,
                () -> interceptor.preHandle(request, new MockHttpServletResponse(), submit));
        assertEquals(DashboardErrorCode.MULTI_SUBMIT_ERROR, error.getErrorCode());
    }

    /**
     * 静的ファイルと制御対象外の画面を開いても、確認中のトークンが変化しないことを検証する。
     *
     * @throws Exception
     *     リクエスト処理に失敗した場合
     */
    @Test
    void preservesPendingTokenForUnrelatedRequests() throws Exception {
        var interceptor = new DashboardAuthInterceptor(new SessionComponent(), mock(HashEncoder.class));
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.getSession().setAttribute(MultiSubmitToken.TOKEN_NAME, "pending");
        var page = new HandlerMethod(new TokenHandlers(), TokenHandlers.class.getMethod("browse"));
        for (Object handler : new Object[] {new ResourceHttpRequestHandler(), page}) {
            assertTrue(interceptor.preHandle(request, response, handler));
            interceptor.postHandle(request, response, handler, null);
            assertEquals("pending", request.getSession().getAttribute(MultiSubmitToken.TOKEN_NAME));
        }
    }

    /**
     * トークン発行、送信、消費の順に進み、再度送信を試みると拒否することを検証する。
     *
     * @throws Exception
     *     ハンドラの取得またはインターセプターの実行に失敗した場合
     */
    @Test
    void consumesTokenAfterUseAndRejectsResubmission() throws Exception {
        var encoder = mock(HashEncoder.class);
        when(encoder.encode(anyString(), eq(""))).thenReturn("test-token");
        var interceptor = new DashboardAuthInterceptor(new SessionComponent(), encoder);
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var controller = new TokenHandlers();
        var init = new HandlerMethod(controller, TokenHandlers.class.getMethod("display"));
        var submit = new HandlerMethod(controller, TokenHandlers.class.getMethod("submit"));

        assertNotNull(init.getMethodAnnotation(NonAuth.class));
        assertTrue(interceptor.preHandle(request, response, init));
        interceptor.postHandle(request, response, init, null);
        assertEquals("test-token", request.getSession().getAttribute(MultiSubmitToken.TOKEN_NAME));
        assertTrue(interceptor.preHandle(request, response, submit));
        interceptor.postHandle(request, response, submit, null);
        assertNull(request.getSession().getAttribute(MultiSubmitToken.TOKEN_NAME));

        var error = assertThrows(SystemException.class,
                () -> interceptor.preHandle(request, response, submit));
        assertEquals(DashboardErrorCode.MULTI_SUBMIT_ERROR, error.getErrorCode());
    }

    /**
     * 多重送信トークンを生成する画面と消費する画面を再現する。
     *
     * @version 1.0.0
     */
    public static class TokenHandlers {

        /**
         * 多重送信制御を行わない閲覧画面を表す。
         */
        public void browse() {
        }

        /**
         * 入力画面の表示時にトークンを発行する。
         */
        @NonAuth
        @MultiSubmitToken(factory = true)
        public void display() {
        }

        /**
         * 送信時にトークンをチェックする。
         */
        @MultiSubmitToken(check = true)
        public void submit() {
        }
    }
}
