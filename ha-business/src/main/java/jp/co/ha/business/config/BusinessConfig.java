package jp.co.ha.business.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jp.co.ha.business.io.file.json.conf.JsonConfig;

/**
 * 業務コンポーネントと、それらが利用する設定 Bean を登録する。
 * 
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@Import(BusinessPropertyConfig.class)
// application-$env.ymlで読み込んでいるため不要
// @PropertySource({
// "classpath:jdbc.properties",
// "classpath:system.properties",
// "classpath:aws.properties",
// "classpath:healthInfo.properties"
// })
@ComponentScan(basePackages = {
        "jp.co.ha.business.api",
        "jp.co.ha.business.cache",
        "jp.co.ha.business.component",
        "jp.co.ha.business.db.crud",
        "jp.co.ha.business.*.service"
})
// @PropertySource("classpath:mail.properties")
public class BusinessConfig implements WebMvcConfigurer {

    /**
     * <pre>
     * ※※※※※application.ymlのspring.config.importや
     * 本クラスでの@PropertySource("classpath:mail.properties")では読み込めないため
     * 各親プロジェクトで
     * freemarker:
     *   template-loader-path: classpath:/templates/mail-templates/
     *   default-encoding: UTF-8
     *   suffix: .ftl 
     *   charset: UTF-8 
     *   cache: false
     * </pre>
     */

    // /** Freemarkerテンプレートパス */
    // @Value("${freemarker.template-loader-path}")
    // private String templateLoaderPath;
    //
    // /** Freemarkerデフォルトエンコード */
    // @Value("${freemarker.default-encoding}")
    // private String defaultEncoding;
    //
    // /**
    // * @return FreeMarkerConfigurer
    // */
    // @Bean
    // FreeMarkerConfigurer freeMarkerConfigurer() {
    // FreeMarkerConfigurer configurer = new FreeMarkerConfigurer();
    // configurer.setTemplateLoaderPath(templateLoaderPath);
    // configurer.setDefaultEncoding(defaultEncoding);
    // return configurer;
    // }

    /**
     * @return PropertySourcesPlaceholderConfigurer
     */
    @Bean
    PropertySourcesPlaceholderConfigurer properties() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    /**
     * @return JsonConfig
     */
    @Bean
    JsonConfig jsonConfig() {
        return new JsonConfig();
    }
}
