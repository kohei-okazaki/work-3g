package jp.co.ha.common.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.handler.MappedInterceptor;

import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;
import jp.co.ha.common.web.interceptor.RequestInterceptor;

/**
 * 共通構成のBeanとMVCインターセプターの登録条件を検証する。
 *
 * @version 1.0.0
 */
public class CommonConfigTest {

    /** 設定値の変換と共通Beanの生成を確かめる。 */
    @Test
    void createsCommonBeansFromSettings() {
        CommonConfig config = new CommonConfig();
        assertEquals(new SystemProperties("20", Environment.DEV),
                config.systemProperties(new CommonConfig.SystemSettings("20", "dev")));
        assertTrue(config.defaultAdvisorAutoProxyCreator().isProxyTargetClass());
        assertNotNull(config.beanValidator());
        assertNotNull(CommonConfig.propertySourcesPlaceholderConfigurer());
    }

    /** リクエスト用インターセプターが任意のURLパスに適用されることを確認する。 */
    @Test
    void registersRequestInterceptorForAllPaths() {
        VisibleRegistry registry = new VisibleRegistry();
        new CommonConfig().addInterceptors(registry);
        assertEquals(1, registry.entries().size());
        MappedInterceptor interceptor = assertInstanceOf(MappedInterceptor.class,
                registry.entries().getFirst());
        assertInstanceOf(RequestInterceptor.class, interceptor.getInterceptor());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/health/info");
        ServletRequestPathUtils.parseAndCache(request);
        assertTrue(interceptor.matches(request));
    }

    /**
     * 構成が登録したインターセプターを検査するレジストリー。
     *
     * @version 1.0.0
     */
    public static class VisibleRegistry extends InterceptorRegistry {

        /**
         * 登録済みのインターセプターを検証用に公開する。
         *
         * @return 構成から登録されたインターセプター
         */
        public List<Object> entries() {
            return getInterceptors();
        }
    }
}
