package jp.co.ha.root.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import jp.co.ha.business.config.BusinessConfig;
import jp.co.ha.common.config.CommonConfig;
import jp.co.ha.db.config.DbConfig;

/**
 * 管理者APIのコンポーネントと管理画面向けの設定を登録する。
 *
 * @version 1.0.0
 */
@Configuration
@EnableConfigurationProperties(ApplicationProperties.class)
@ComponentScan({
        "jp.co.ha.root.config",
        "jp.co.ha.root.base.*",
        "jp.co.ha.root.contents.*.controller",
        "jp.co.ha.root.contents.*.component" })
// commonプロジェクトなどのbean定義を読込
@Import({
        CommonConfig.class,
        DbConfig.class,
        BusinessConfig.class
})
public class RootConfig {

}
