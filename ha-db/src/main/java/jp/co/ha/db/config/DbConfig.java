package jp.co.ha.db.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.PropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * MyBatis、マスタキャッシュ、DB共通AOPとユーザ書き込み用トランザクションの構成を登録する。
 *
 * @version 1.0.0
 */
@Configuration
@Import(DbCacheConfig.class)
@ComponentScan(basePackages = "jp.co.ha.db.aspect")
@MapperScan("jp.co.ha.db.mapper")
@PropertySource("classpath:/mybatis.properties")
public class DbConfig {

    /**
     * ユーザと関連レコードの書き込みに使うテンプレートを構成する。
     *
     * @param transactionManager
     *     MyBatisと同じデータソースを管理するトランザクションマネージャー
     * @return 既存トランザクションに参加し、新規開始時にREAD_COMMITTEDで読み書きするテンプレート
     */
    @Bean(defaultCandidate = false)
    TransactionTemplate userWriteTransactionTemplate(PlatformTransactionManager transactionManager) {
        var template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return template;
    }

}
