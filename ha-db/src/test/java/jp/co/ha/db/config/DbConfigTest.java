package jp.co.ha.db.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import javax.sql.DataSource;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.zaxxer.hikari.HikariDataSource;

import jp.co.ha.common.db.EntityCrypter;
import jp.co.ha.db.mapper.UserMapper;
import jp.co.ha.db.mapper.custom.AccountRecoveryMapper;

/**
 * 環境別設定を使うJDBC自動構成と、MyBatis、明示的トランザクション、キャッシュの構成を検証する。
 *
 * @version 1.0.0
 */
public class DbConfigTest {

    /**
     * 両プロファイルで標準環境変数から接続情報を取得し、JDBCドライバを自動判定して MyBatis、JDBC、キャッシュを構成できることを確認する。
     *
     * @param profile
     *     起動時に有効にするプロファイル
     */
    @ParameterizedTest
    @ValueSource(strings = { "local", "dev" })
    void autoConfiguresDatabaseAndCache(String profile) {
        String url = "jdbc:h2:mem:auto_config_" + profile;
        new ApplicationContextRunner()
                .withInitializer(context -> context.getEnvironment().getPropertySources()
                        .replace("systemEnvironment",
                                new SystemEnvironmentPropertySource("systemEnvironment",
                                        Map.of(
                                                "SPRING_DATASOURCE_URL", url,
                                                "SPRING_DATASOURCE_USERNAME", "sa",
                                                "SPRING_DATASOURCE_PASSWORD",
                                                "h2-test-password"))))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withConfiguration(
                        AutoConfigurations.of(DataSourceAutoConfiguration.class,
                                DataSourceTransactionManagerAutoConfiguration.class,
                                MybatisAutoConfiguration.class,
                                CacheAutoConfiguration.class))
                .withUserConfiguration(DbConfig.class)
                .withBean(EntityCrypter.class, () -> mock(EntityCrypter.class))
                .withPropertyValues("spring.config.import=classpath:/common.yml",
                        "spring.profiles.active=" + profile,
                        "spring.datasource.hikari.transaction-isolation=TRANSACTION_REPEATABLE_READ")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var cacheManager = assertInstanceOf(CaffeineCacheManager.class,
                            context.getBean(CacheManager.class));
                    var cacheDurations = Map.of("bmiRangeMt", Duration.ofMinutes(30),
                            "rootRoleMt", Duration.ofMinutes(90));
                    assertEquals(cacheDurations.keySet(),
                            Set.copyOf(cacheManager.getCacheNames()));
                    for (var entry : cacheDurations.entrySet()) {
                        var cache = assertInstanceOf(CaffeineCache.class,
                                cacheManager.getCache(entry.getKey()));
                        var policy = cache.getNativeCache().policy();
                        assertEquals(entry.getValue(), policy.expireAfterWrite()
                                .orElseThrow().getExpiresAfter());
                        assertEquals(1L, policy.eviction().orElseThrow().getMaximum());
                    }
                    var bmiCache = cacheManager.getCache("bmiRangeMt");
                    bmiCache.put("range", "normal");
                    assertEquals("normal", bmiCache.get("range", String.class));
                    assertNull(cacheManager.getCache("unknown"));

                    var dataSource = assertInstanceOf(HikariDataSource.class,
                            context.getBean(DataSource.class));
                    assertEquals(url, dataSource.getJdbcUrl());
                    assertEquals("org.h2.Driver", dataSource.getDriverClassName());
                    assertEquals("sa", dataSource.getUsername());
                    assertEquals("h2-test-password", dataSource.getPassword());
                    assertEquals(8, dataSource.getMaximumPoolSize());
                    assertEquals(0, dataSource.getMinimumIdle());

                    var manager = assertInstanceOf(JdbcTransactionManager.class,
                            context.getBean(PlatformTransactionManager.class));
                    assertSame(dataSource, manager.getDataSource());
                    var sessionFactory = context.getBean(SqlSessionFactory.class);
                    var sessionTemplate = context.getBean(SqlSessionTemplate.class);
                    assertSame(sessionFactory, sessionTemplate.getSqlSessionFactory());
                    var factoryBeanName = context.getBeanFactory()
                            .getBeanDefinition("sqlSessionFactory")
                            .getFactoryBeanName();
                    assertNotNull(factoryBeanName);
                    assertInstanceOf(MybatisAutoConfiguration.class,
                            context.getBean(factoryBeanName));

                    var myBatis = sessionFactory.getConfiguration();
                    assertSame(dataSource, myBatis.getEnvironment().getDataSource());
                    assertEquals(Long.class,
                            myBatis.getTypeAliasRegistry().resolveAlias("BIGINT"));
                    assertNotNull(context.getBean(UserMapper.class));
                    assertNotNull(context.getBean(AccountRecoveryMapper.class));
                    assertTrue(myBatis.hasStatement(
                            UserMapper.class.getName() + ".selectByExample"));
                    assertTrue(myBatis.hasStatement(
                            AccountRecoveryMapper.class.getName() + ".findByAddress"));

                    assertFalse(context.containsBean("transactionDefinition"));
                    var template = context.getBean("userWriteTransactionTemplate",
                            TransactionTemplate.class);
                    assertSame(manager, template.getTransactionManager());
                    assertEquals(TransactionDefinition.PROPAGATION_REQUIRED,
                            template.getPropagationBehavior());
                    assertEquals(TransactionDefinition.ISOLATION_READ_COMMITTED,
                            template.getIsolationLevel());
                    assertFalse(template.isReadOnly());
                    try (Connection connection = dataSource.getConnection()) {
                        assertEquals(Connection.TRANSACTION_REPEATABLE_READ,
                                connection.getTransactionIsolation());
                    }
                });
    }
}
