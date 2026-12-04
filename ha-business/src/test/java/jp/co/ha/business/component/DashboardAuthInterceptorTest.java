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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.method.HandlerMethod;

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
     * トークン発行、送信、消費の順に進み、再度送信を試みると拒否することを検証する。
     *
     * @throws Exception
     *     ハンドラの取得またはインターセプターの実行に失敗した場合
     */
    @Test
    void consumesTokenAfterUseAndRejectsResubmission() throws Exception {
        var interceptor = new DashboardAuthInterceptor();
        var encoder = mock(HashEncoder.class);
        when(encoder.encode(anyString(), eq(""))).thenReturn("test-token");
        ReflectionTestUtils.setField(interceptor, "encoder", encoder);
        ReflectionTestUtils.setField(interceptor, "sessionComponent", new SessionComponent());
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
