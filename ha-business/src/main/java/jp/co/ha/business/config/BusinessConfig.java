package jp.co.ha.business.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jp.co.ha.business.io.file.json.conf.JsonConfig;

/**
 * 業務コンポーネントと、それらが利用する設定 Bean を登録する。
 * 
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@Import({ BusinessPropertyConfig.class, JsonConfig.class })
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

    // メール用のFreeMarkerテンプレートの配置先は、各アプリケーションのapplication.ymlで設定する。
}
