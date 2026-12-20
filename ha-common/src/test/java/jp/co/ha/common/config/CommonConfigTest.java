package jp.co.ha.common.config;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.handler.MappedInterceptor;
import org.springframework.web.util.ServletRequestPathUtils;

import io.micrometer.core.instrument.MeterRegistry;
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
     * Spring Bootの自動構成が提供するJakarta Validatorで入力を検証できることを確認する。
     */
    @Test
    void createsCommonBeanValidator() {
        new ApplicationContextRunner()
                .withConfiguration(
                        AutoConfigurations.of(ValidationAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasSingleBean(Validator.class);
                    var validator = new CommonConfig()
                            .beanValidator(context.getBean(Validator.class));
                    assertTrue(validator.validate(new SystemProperties(null, null))
                            .hasError());
                });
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
                    assertEquals(new SystemProperties("20", environment),
                            context.getBean(SystemProperties.class));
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
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(BindValidationException.class);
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
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("system.env");
                });
    }

    /** リクエスト用インターセプターが任意のURLパスに適用されることを確認する。 */
    @Test
    void registersRequestInterceptorForAllPaths() {
        VisibleRegistry registry = new VisibleRegistry();
        new CommonConfig().requestLogging(mock(MeterRegistry.class))
                .addInterceptors(registry);
        assertEquals(1, registry.entries().size());
        MappedInterceptor interceptor = assertInstanceOf(MappedInterceptor.class,
                registry.entries().getFirst());
        assertInstanceOf(RequestInterceptor.class, interceptor.getInterceptor());
        MockHttpServletRequest request = new MockHttpServletRequest("GET",
                "/health/info");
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
