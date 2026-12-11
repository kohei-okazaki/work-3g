package jp.co.ha.db.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.transaction.support.DefaultTransactionDefinition;

/**
 * MyBatisとキャッシュの自動構成に必要な設定を読み込み、Mapperの検索範囲と明示的トランザクションの定義を登録する。
 *
 * @version 1.0.0
 */
@Configuration
@EnableCaching
@ComponentScan(basePackages = "jp.co.ha.db.aspect")
@MapperScan("jp.co.ha.db.mapper")
@PropertySource({ "classpath:/mybatis.properties", "classpath:/db-cache.properties" })
public class DbConfig {

    /**
     * 既存トランザクションに参加し、分離レベルをコミット済み読み取りとする定義を生成する。
     *
     * @return 読み書きを許可するトランザクション定義
     */
    @Bean
    DefaultTransactionDefinition transactionDefinition() {
        DefaultTransactionDefinition definition = new DefaultTransactionDefinition();
        definition.setPropagationBehavior(
                DefaultTransactionDefinition.PROPAGATION_REQUIRED);
        definition
                .setIsolationLevel(DefaultTransactionDefinition.ISOLATION_READ_COMMITTED);
        definition.setReadOnly(false);
        return definition;
    }

}
