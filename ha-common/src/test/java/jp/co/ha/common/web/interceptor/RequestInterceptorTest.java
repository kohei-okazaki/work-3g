package jp.co.ha.common.web.interceptor;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jp.co.ha.common.log.MDC;

/**
 * 静的リソースと動的なリクエストでの識別子の扱いを検証する。
 *
 * @version 1.0.0
 */
public class RequestInterceptorTest {

    /**
     * 静的リソースではリクエスト識別子を発行せず、コントローラー呼び出しでは発行することを確認する。
     *
     * @throws Exception
     *     ハンドラーの実行に失敗した場合
     */
    @Test
    void assignsRequestIdOnlyToDynamicRequests() throws Exception {
        var registry = new SimpleMeterRegistry();
        BaseInterceptor interceptor = new RequestInterceptor(registry);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/health/detail");
        MockHttpServletResponse response = new MockHttpServletResponse();
        ResourceHttpRequestHandler staticHandler = new ResourceHttpRequestHandler();
        HandlerMethod handler = new HandlerMethod(this,
                getClass().getDeclaredMethod("assignsRequestIdOnlyToDynamicRequests"));
        MDC.remove("id");
        try {
            assertTrue(interceptor.preHandle(request, response, staticHandler));
            interceptor.afterCompletion(request, response, staticHandler, null);
            assertEquals("<NULL>", MDC.get("id"));

            assertTrue(interceptor.preHandle(request, response, handler));
            assertEquals(20, MDC.get("id").length());
            interceptor.afterCompletion(request, response, handler, null);
        } finally {
            registry.close();
            MDC.remove("id");
        }
    }
}
