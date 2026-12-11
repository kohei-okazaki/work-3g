package jp.co.ha.common.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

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
public class CommonConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RequestInterceptor()).addPathPatterns("/**");
    }

    /**
     * アプリケーション共通の入力検証で使用するバリデーターを生成する。
     *
     * @return 入力検証用のバリデーター
     */
    @Bean
    @SuppressWarnings("rawtypes")
    BeanValidator beanValidator() {
        return new BeanValidator();
    }

}
