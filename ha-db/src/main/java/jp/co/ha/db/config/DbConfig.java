package jp.co.ha.db.config;

import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.DefaultTransactionDefinition;

/**
 * 自動構成されたデータソースを使うMyBatis、明示的トランザクションの定義、マスターキャッシュを設定する。
 * 
 * @version 1.0.0
 */
@Configuration
@EnableTransactionManagement
@EnableCaching
@ComponentScan(basePackages = "jp.co.ha.db.aspect")
@MapperScan("jp.co.ha.db.mapper")
public class DbConfig {

    /**
     * 既存の MyBatis 設定ファイルを使い、共通のデータソースに接続する。
     *
     * @param dataSource
     *     アプリケーション共通のデータソース
     * @return MyBatis のセッションファクトリー
     * @throws Exception
     *     SqlSessionFactoryの生成に失敗した場合
     */
    @Bean
    SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
        SqlSessionFactoryBean sqlSessionFactory = new SqlSessionFactoryBean();
        sqlSessionFactory.setDataSource(dataSource);
        sqlSessionFactory.setConfigLocation(new ClassPathResource("mybatis-config.xml"));
        return sqlSessionFactory.getObject();
    }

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
