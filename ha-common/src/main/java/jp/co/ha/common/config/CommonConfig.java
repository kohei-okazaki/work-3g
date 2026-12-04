package jp.co.ha.common.config;

import org.springframework.aop.framework.autoproxy.DefaultAdvisorAutoProxyCreator;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jp.co.ha.common.db.JdbcProperties;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.interceptor.RequestInterceptor;

/**
 * commonプロジェクトのConfigクラス
 * 
 * @version 1.0.0
 */
@Configuration
@EnableConfigurationProperties({ JdbcProperties.class, CommonConfig.SystemSettings.class })
// application-$env.ymlで読み込んでいるため不要
// @PropertySource({ "classpath:jdbc.properties", "classpath:system.properties"
// })
@ComponentScan(basePackages = {
        "jp.co.ha.common.aws",
        "jp.co.ha.common.crypt",
        "jp.co.ha.common.db",
        "jp.co.ha.common.io",
        "jp.co.ha.common.system",
        "jp.co.ha.common.web.api.aspect"
})
public class CommonConfig implements WebMvcConfigurer {

    /**
     * 登録したAdvisorを対象Beanに適用するための自動プロキシ生成処理を構成する。
     *
     * @return Advisorを使用する自動プロキシ生成処理
     */
    @Bean
    DefaultAdvisorAutoProxyCreator defaultAdvisorAutoProxyCreator() {
        DefaultAdvisorAutoProxyCreator proxyCreator = new DefaultAdvisorAutoProxyCreator();
        proxyCreator.setProxyTargetClass(true);
        return proxyCreator;
    }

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

    /**
     * 設定プロパティの参照を実際の値に置き換えるための処理を構成する。
     *
     * @return プロパティを解決するプレースホルダー設定処理
     */
    @Bean
    static PropertySourcesPlaceholderConfigurer propertySourcesPlaceholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    /**
     * 設定ファイルの環境名を既存の列挙型に変換する。
     *
     * @param settings
     *     バインド済みの共通設定
     * @return 共通処理が参照する設定
     */
    @Bean
    SystemProperties systemProperties(SystemSettings settings) {
        return new SystemProperties(settings.paging(), Environment.of(settings.env()));
    }

    /**
     * system.properties のキーを共通設定へバインドするための入力。
     *
     * @param paging
     *     ページング数の設定値
     * @param env
     *     設定ファイルに記載された環境名
     * @version 1.0.0
     */
    @ConfigurationProperties("system")
    @Validated
    record SystemSettings(@NotNull String paging, @NotNull String env) {
    }

}
