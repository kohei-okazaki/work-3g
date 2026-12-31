package jp.co.ha.business.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jp.co.ha.business.aihealth.service.AiHealthRetention;
import jp.co.ha.business.io.file.json.conf.JsonConfig;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;

/**
 * 業務コンポーネントと、それらが利用する設定 Bean を登録する。
 * 
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@Import({ JsonConfig.class, PasswordConfig.class })
@EnableConfigurationProperties({ HealthInfoProperties.class, AiHealthRetention.class })
@ComponentScan(basePackages = {
        "jp.co.ha.business.api",
        "jp.co.ha.business.cache",
        "jp.co.ha.business.healthinfo.calculator",
        "jp.co.ha.business.component",
        "jp.co.ha.business.db.crud",
        "jp.co.ha.business.*.service"
}, excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
        pattern = "jp[.]co[.]ha[.]business[.]recovery[.].*"))
public class BusinessConfig implements WebMvcConfigurer {

    /**
     * 同意・利用日・料金適用時点を同じ日本時間で扱う。
     *
     * @return AI健康分析の業務時計
     */
    @Bean
    Clock aiHealthClock() {
        return Clock.system(ZoneId.of("Asia/Tokyo"));
    }

    // メール用のFreeMarkerテンプレートの配置先は、各アプリケーションのapplication.ymlで設定する。
}
