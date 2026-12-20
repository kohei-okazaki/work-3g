package jp.co.ha.common.web.interceptor;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jp.co.ha.common.log.MDC;

/**
 * 共通リクエストログの計測範囲と入力情報の保護を検証する。
 *
 * @version 1.0.0
 */
@ExtendWith(OutputCaptureExtension.class)
public class RequestInterceptorBoundaryTest {

    /** スレッドを再利用する他のテストに識別子を残さない。 */
    @AfterEach
    void clearRequestId() {
        MDC.remove("id");
    }

    /**
     * 開始と例外終了でヒープのみを再計測し、入力値を含めず同じ識別子で追跡する。
     *
     * @param output
     *     リクエスト処理中の出力
     * @throws Exception
     *     リクエスト処理失敗時
     */
    @Test
    void logsCurrentHeapWithoutRequestValues(CapturedOutput output) throws Exception {
        var request = new MockHttpServletRequest("POST", "/unit/private-path");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE,
                "/unit/{id}");
        request.addParameter("sort", "private-first", "private-second");
        request.addParameter("filter", "");
        request.addHeader("X-Unit", "private-one");
        request.addHeader("X-Unit", "private-two");
        request.addHeader("Authorization", "private-header");
        var response = new MockHttpServletResponse();
        var handler = new HandlerMethod(this,
                getClass().getDeclaredMethod("clearRequestId"));
        var registry = new SimpleMeterRegistry();
        try {
            var interceptor = new RequestInterceptor(registry);
            var young = new AtomicLong(512);
            Gauge.builder("jvm.memory.used", young::get)
                    .tags("area", "heap", "id", "young").register(registry);
            Gauge.builder("jvm.memory.used", () -> 1024 * 1024 + 512)
                    .tags("area", "heap", "id", "old").register(registry);
            Gauge.builder("jvm.memory.used", () -> 8192).tag("area", "nonheap")
                    .register(registry);
            assertTrue(interceptor.preHandle(request, response, handler));
            String id = MDC.get("id");
            assertEquals(20, id.length());
            young.set(0);
            interceptor.afterCompletion(request, response, handler,
                    new IllegalStateException("test"));
            assertEquals(id, MDC.get("id"));
            assertThat(output.getAll())
                    .contains("START ",
                            "#clearRequestId[URI=/unit/{id},METHOD=POST],Memory=1,025KB",
                            "END ", "#clearRequestId,Memory=1,024KB")
                    .doesNotContain("private-");
        } finally {
            registry.close();
        }
    }

    /**
     * 動的ハンドラーでは未登録をゼロと区別し、ヘッダー取得ができなくても完了できる。
     *
     * @param output
     *     リクエスト処理中の出力
     * @throws Exception
     *     リクエスト処理失敗時
     */
    @Test
    void handlesMissingMetersAndUnavailableHeaders(CapturedOutput output)
            throws Exception {
        var request = spy(new MockHttpServletRequest("GET", "/unit"));
        doThrow(new IllegalStateException("headers unavailable")).when(request)
                .getHeaderNames();
        var response = new MockHttpServletResponse();
        var handler = new Object();
        var registry = new SimpleMeterRegistry();
        try {
            Gauge.builder("jvm.memory.used", () -> 0).tag("area", "nonheap")
                    .register(registry);
            var interceptor = new RequestInterceptor(registry);
            assertTrue(interceptor.preHandle(request, response, handler));
            assertEquals(20, MDC.get("id").length());
            interceptor.afterCompletion(request, response, handler, null);
            verify(request, never()).getHeaderNames();
            assertThat(output.getAll()).contains("METHOD=GET],Memory=N/A",
                    "END Memory=N/A");
        } finally {
            registry.close();
        }
    }

    /**
     * 一部のプールが計測不能なら合計を表示せず、ゼロは有効な値として扱う。
     *
     * @param invalid
     *     計測不能な値
     * @param output
     *     リクエスト処理中の出力
     * @throws Exception
     *     リクエスト処理失敗時
     */
    @ParameterizedTest
    @ValueSource(doubles = { -1, Double.NaN, Double.POSITIVE_INFINITY })
    void distinguishesInvalidReadingFromZero(double invalid, CapturedOutput output)
            throws Exception {
        var registry = new SimpleMeterRegistry();
        try {
            var first = new AtomicLong(1024);
            Gauge.builder("jvm.memory.used", first::get)
                    .tags("area", "heap", "id", "first").register(registry);
            Gauge.builder("jvm.memory.used", () -> first.get() > 0 ? invalid : 0)
                    .tags("area", "heap", "id", "second").register(registry);
            var interceptor = new RequestInterceptor(registry);
            var request = new MockHttpServletRequest("GET", "/unit");
            var response = new MockHttpServletResponse();
            var handler = new Object();
            assertTrue(interceptor.preHandle(request, response, handler));
            first.set(0);
            interceptor.afterCompletion(request, response, handler, null);
            assertThat(output.getAll()).contains("METHOD=GET],Memory=N/A",
                    "END Memory=0KB");
        } finally {
            registry.close();
        }
    }

    /**
     * 静的リソースと INFO 無効時はゲージを検索しない。
     *
     * @throws Exception
     *     リクエスト処理失敗時
     */
    @Test
    void skipsMetricsWhenNotLogging() throws Exception {
        var registry = mock(MeterRegistry.class);
        var interceptor = new RequestInterceptor(registry);
        var request = new MockHttpServletRequest("GET", "/unit");
        var response = new MockHttpServletResponse();
        var resource = new ResourceHttpRequestHandler();
        assertTrue(interceptor.preHandle(request, response, resource));
        interceptor.afterCompletion(request, response, resource, null);
        var logger = (Logger) LoggerFactory.getLogger(RequestInterceptor.class);
        Level original = logger.getLevel();
        try {
            logger.setLevel(Level.WARN);
            var handler = new Object();
            assertTrue(interceptor.preHandle(request, response, handler));
            assertEquals(20, MDC.get("id").length());
            interceptor.afterCompletion(request, response, handler, null);
            verifyNoInteractions(registry);
        } finally {
            logger.setLevel(original);
        }
    }
}
