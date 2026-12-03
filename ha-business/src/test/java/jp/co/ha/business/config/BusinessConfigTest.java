package jp.co.ha.business.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import jp.co.ha.business.io.file.json.conf.JsonConfig;

/**
 * 業務コンポーネントが利用するプレースホルダー処理とJSON Beanの構成を検証する。
 *
 * @version 1.0.0
 */
public class BusinessConfigTest {

    /**
     * 業務設定から作るコンフィギュラが外部プロパティの値を解決することを検証する。
     */
    @Test
    void suppliesPlaceholderResolverAndJsonConfiguration() {
        var config = new BusinessConfig();
        var propertySources = config.properties();
        var settings = new Properties();
        settings.setProperty("healthinfo.api.url", "https://api.example.test/");
        propertySources.setProperties(settings);
        var beans = new DefaultListableBeanFactory();

        propertySources.postProcessBeanFactory(beans);

        assertEquals("https://api.example.test/", beans.resolveEmbeddedValue("${healthinfo.api.url}"));
        assertInstanceOf(JsonConfig.class, config.jsonConfig());
    }
}
