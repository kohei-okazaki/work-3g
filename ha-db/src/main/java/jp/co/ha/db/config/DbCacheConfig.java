package jp.co.ha.db.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.cache.autoconfigure.CacheManagerCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;

/**
 * Spring Bootが自動構成するキャッシュマネージャーに、マスタごとの保持期間を持つキャッシュを登録する。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
@PropertySource("classpath:/db-cache.properties")
public class DbCacheConfig {

    /**
     * BMI範囲マスタと管理者権限マスタに個別のCaffeine設定を適用する。
     *
     * @param bmiRangeSpec
     *     BMI範囲マスタ用のCaffeine設定
     * @param rootRoleSpec
     *     管理者権限マスタ用のCaffeine設定
     * @param tickerProvider
     *     経過時間の取得元。未登録の場合はシステムの単調増加時計を使用する
     * @return マスタキャッシュを登録するカスタマイザー
     */
    @Bean
    CacheManagerCustomizer<CaffeineCacheManager> masterCacheCustomizer(
            @Value("${ha-db.cache.bmi-range-mt.spec}") String bmiRangeSpec,
            @Value("${ha-db.cache.root-role-mt.spec}") String rootRoleSpec,
            ObjectProvider<Ticker> tickerProvider) {
        Ticker ticker = tickerProvider.getIfAvailable(Ticker::systemTicker);
        return manager -> {
            manager.registerCustomCache("bmiRangeMt", Caffeine.from(bmiRangeSpec).ticker(ticker).build());
            manager.registerCustomCache("rootRoleMt", Caffeine.from(rootRoleSpec).ticker(ticker).build());
        };
    }
}
