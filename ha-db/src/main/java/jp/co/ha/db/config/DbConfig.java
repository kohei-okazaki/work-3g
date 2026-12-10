package jp.co.ha.db.config;

import java.util.ArrayList;
import java.util.List;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.DefaultTransactionDefinition;

/**
 * MyBatis自動構成で使用する設定ファイルとMapperの検索範囲、明示的トランザクションの定義、マスターキャッシュを設定する。
 *
 * @version 1.0.0
 */
@Configuration
@EnableTransactionManagement
@EnableCaching
@ComponentScan(basePackages = "jp.co.ha.db.aspect")
@MapperScan("jp.co.ha.db.mapper")
@PropertySource("classpath:/mybatis.properties")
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

    /**
     * BMI範囲マスタのキャッシュを管理するコンポーネントを生成する。
     *
     * @return BMI範囲マスタ用のメモリ内キャッシュを登録したキャッシュマネージャー
     */
    @Bean
    CacheManager cacheManager() {
        SimpleCacheManager cacheManager = new SimpleCacheManager();
        List<Cache> caches = new ArrayList<>();
        caches.add(new ConcurrentMapCache("bmiRangeMt"));
        cacheManager.setCaches(caches);
        return cacheManager;
    }

}
