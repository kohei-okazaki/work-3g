package jp.co.ha.common.web.interceptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.method.HandlerMethod;

import jp.co.ha.common.log.MDC;

/**
 * 複数値を持つリクエストと取得失敗時の挙動を検証する。
 *
 * @version 1.0.0
 */
public class RequestInterceptorBoundaryTest {

    /** スレッドを再利用する他のテストに識別子を残さない。 */
    @AfterEach
    void clearRequestId() {
        MDC.remove("id");
    }

    /**
     * 複数の値と空の値を区別し、例外終了時も同じリクエストを追跡できる。
     *
     * @throws Exception
     *     リクエスト処理失敗時
     */
    @Test
    void formatsMultipleValues() throws Exception {
        var request = new MockHttpServletRequest("POST", "/unit");
        request.addParameter("sort", "a", "b");
        request.addParameter("filter", "");
        request.addHeader("X-Unit", "one");
        request.addHeader("X-Unit", "two");
        request.addHeader("X-Mode", "test");
        var interceptor = new RequestInterceptor();
        var response = new MockHttpServletResponse();
        var handler = new HandlerMethod(this, getClass().getDeclaredMethod("formatsMultipleValues"));
        assertTrue(interceptor.preHandle(request, response, handler));
        String id = MDC.get("id");
        assertEquals(20, id.length());
        assertEquals("?sort=a,b&filter=", ReflectionTestUtils.invokeMethod(interceptor, "getParameter", request));
        assertEquals("one,two,test", ReflectionTestUtils.invokeMethod(interceptor, "getHeader", request));
        interceptor.afterCompletion(request, response, handler, new IllegalStateException("test"));
        assertEquals(id, MDC.get("id"));
    }

    /**
     * メソッド以外の動的ハンドラでも識別子を付与し、ヘッダー取得障害を伝播する。
     *
     * @throws Exception
     *     リクエスト処理失敗時
     */
    @Test
    void propagatesHeaderFailure() throws Exception {
        var request = spy(new MockHttpServletRequest("GET", "/unit"));
        var response = new MockHttpServletResponse();
        var interceptor = new RequestInterceptor();
        var handler = new Object();
        assertTrue(interceptor.preHandle(request, response, handler));
        assertEquals(20, MDC.get("id").length());
        var failure = new IllegalStateException("headers unavailable");
        doThrow(failure).when(request).getHeaderNames();
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> interceptor.preHandle(request, response, handler)));
    }
}
