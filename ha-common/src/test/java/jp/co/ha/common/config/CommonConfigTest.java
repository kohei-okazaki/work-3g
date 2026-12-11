package jp.co.ha.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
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

    /**
     * 共通の入力検証Beanが生成されることを確認する。
     */
    @Test
    void createsCommonBeanValidator() {
        assertNotNull(new CommonConfig().beanValidator());
    }

    /**
     * 既存のキーからページング件数と実行環境を取得できることを確認する。
     *
     * @param value
     *     設定上の実行環境名
     * @param environment
     *     対応する環境の列挙定数
     */
    @ParameterizedTest
    @CsvSource({ "local,LOCAL", "dev,DEV" })
    void bindsSystemProperties(String value, Environment environment) {
        new ApplicationContextRunner().withUserConfiguration(SystemBinding.class)
                .withPropertyValues("system.paging=20", "system.env=" + value)
                .run(context -> {
                    assertThat(context).hasSingleBean(SystemProperties.class);
                    assertEquals(new SystemProperties("20", environment), context.getBean(SystemProperties.class));
                });
    }

    /**
     * 必須のシステム設定が不足している場合に起動が失敗することを確認する。
     *
     * @param property
     *     起動時に指定する片方の設定
     */
    @ParameterizedTest
    @ValueSource(strings = { "system.paging=20", "system.env=local" })
    void rejectsMissingSystemProperty(String property) {
        new ApplicationContextRunner().withUserConfiguration(SystemBinding.class)
                .withPropertyValues(property)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(BindValidationException.class);
                });
    }

    /**
     * 未定義の実行環境を設定の読み込み時に検出することを確認する。
     */
    @Test
    void rejectsUnknownEnvironment() {
        new ApplicationContextRunner().withUserConfiguration(SystemBinding.class)
                .withPropertyValues("system.paging=20", "system.env=unknown")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("system.env");
                });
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
     * 共通設定の型を検証するためにバインド対象を登録する。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(SystemProperties.class)
    public static class SystemBinding {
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
