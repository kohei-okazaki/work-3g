package jp.co.ha.common.web.interceptor;

import java.lang.reflect.Method;
import java.text.NumberFormat;
import java.util.Collection;
import java.util.Locale;
import java.util.function.Supplier;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.util.function.SingletonSupplier;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.log.MDC;
import jp.co.ha.common.util.StringUtil;

/**
 * 動的リクエストに識別子を付け、処理前後のJVMヒープ使用量を記録する。
 *
 * @version 1.0.0
 */
public class RequestInterceptor extends BaseWebInterceptor {

    /** 受信したリクエストと処理前後の情報を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(RequestInterceptor.class);
    /** Bootがメトリクスを登録した後、初回のログ出力時に解決するヒーププールのゲージ。 */
    private final SingletonSupplier<Collection<Gauge>> heapGauges;

    /**
     * 同一アプリケーションの標準ゲージを使用する。
     *
     * @param registry
     *     Spring Bootが構成した計測レジストリー
     */
    public RequestInterceptor(MeterRegistry registry) {
        this(() -> registry.find("jvm.memory.used").tag("area", "heap").gauges());
    }

    /**
     * リクエストごとの全メトリクス検索を避け、ゲージへの参照だけを再利用する。
     *
     * @param heapGauges
     *     ヒーププールのゲージを検索する処理
     */
    private RequestInterceptor(Supplier<Collection<Gauge>> heapGauges) {
        this.heapGauges = SingletonSupplier.of(heapGauges);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler) {
        if (isStaticResource(handler)) {
            return true;
        }

        MDC.put("id", StringUtil.getRandamStr(20));
        if (logger.isInfoEnabled()) {
            // 入力値や認証情報を含むURI、パラメータ、ヘッダーは記録しない。
            Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            logger.info("START " + handlerName(handler)
                    + "[URI=" + (pattern == null ? "N/A" : pattern)
                    + ",METHOD=" + request.getMethod() + "],Memory=" + memoryUsage());
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
            Object handler, Exception e) {
        if (!isStaticResource(handler) && logger.isInfoEnabled()) {
            String name = handlerName(handler);
            logger.info("END " + (name.isEmpty() ? "" : name + ",") + "Memory=" + memoryUsage());
        }
    }

    /**
     * コントローラーの呼び出し先を特定する。
     *
     * @param handler
     *     リクエストの処理先
     * @return クラス名とメソッド名。メソッド以外の場合は空文字
     */
    private String handlerName(Object handler) {
        if (handler instanceof HandlerMethod handlerMethod) {
            Method method = handlerMethod.getMethod();
            return method.getDeclaringClass().getName() + "#" + method.getName();
        }
        return "";
    }

    /**
     * 各ヒーププールの現在値をバイト単位で合算してからログ用のKBに変換する。
     *
     * @return 桁区切り付きの使用量。全プールを計測できない場合はN/A
     */
    private String memoryUsage() {
        Collection<Gauge> gauges = heapGauges.obtain();
        if (gauges.isEmpty()) {
            return "N/A";
        }
        double bytes = 0;
        for (Gauge gauge : gauges) {
            double used = gauge.value();
            if (!Double.isFinite(used) || used < 0) {
                return "N/A";
            }
            bytes += used;
        }
        return NumberFormat.getIntegerInstance(Locale.ROOT).format((long) bytes / 1024) + "KB";
    }
}
