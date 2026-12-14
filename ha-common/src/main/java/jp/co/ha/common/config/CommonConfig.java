package jp.co.ha.common.config;

import jakarta.validation.Validator;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import io.micrometer.core.instrument.MeterRegistry;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.interceptor.RequestInterceptor;

/**
 * 共通コンポーネント、システムとAWSの設定、Webの共通処理を登録する。
 * 
 * @version 1.0.0
 */
@Configuration
@EnableConfigurationProperties({ SystemProperties.class, AwsProperties.class })
@ComponentScan(basePackages = {
        "jp.co.ha.common.aws",
        "jp.co.ha.common.crypt",
        "jp.co.ha.common.db",
        "jp.co.ha.common.io",
        "jp.co.ha.common.system",
        "jp.co.ha.common.web.api.aspect"
})
public class CommonConfig {

    /**
     * WebアプリケーションのリクエストログにActuatorのレジストリーを渡す。
     *
     * @param meterRegistry
     *     Spring Bootが構成した計測レジストリー
     * @return 全パスにリクエストログを適用するMVC設定
     */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    WebMvcConfigurer requestLogging(MeterRegistry meterRegistry) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new RequestInterceptor(meterRegistry)).addPathPatterns("/**");
            }
        };
    }

    /**
     * 手動検証で使用する共通バリデーターを登録する。
     *
     * @param validator
     *     Spring Bootが構成したJakarta Validator
     * @return 入力検証用のバリデーター
     */
    @Bean
    BeanValidator beanValidator(Validator validator) {
        return new BeanValidator(validator);
    }

}
