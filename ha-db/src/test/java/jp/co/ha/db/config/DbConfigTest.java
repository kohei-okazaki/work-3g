package jp.co.ha.db.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

import java.sql.Connection;

import javax.sql.DataSource;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;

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
     * 環境別の接続設定でMyBatisが自動構成され、既存のMapperとトランザクション設定を利用できることを確認する。
     *
     * @param profile
     *     インポート対象の環境別設定
     */
    @ParameterizedTest
    @ValueSource(strings = { "local", "dev" })
    void autoConfiguresSharedDataSourceAndAppliesReadCommitted(String profile) {
        String url = "jdbc:h2:mem:auto_config_" + profile;
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
                        DataSourceTransactionManagerAutoConfiguration.class, MybatisAutoConfiguration.class))
                .withUserConfiguration(DbConfig.class)
                .withBean(EntityCrypter.class, () -> mock(EntityCrypter.class))
                .withPropertyValues("spring.config.import=classpath:/" + profile + "/jdbc.properties",
                        "DB_URL=" + url, "DB_USER=sa", "DB_PW=",
                        "spring.datasource.driver-class-name=org.h2.Driver",
                        "spring.datasource.hikari.transaction-isolation=TRANSACTION_REPEATABLE_READ")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var dataSource = assertInstanceOf(HikariDataSource.class,
                            context.getBean(DataSource.class));
                    assertEquals(url, dataSource.getJdbcUrl());
                    assertEquals("sa", dataSource.getUsername());
                    assertEquals(8, dataSource.getMaximumPoolSize());
                    assertEquals(0, dataSource.getMinimumIdle());

                    var manager = assertInstanceOf(JdbcTransactionManager.class,
                            context.getBean(PlatformTransactionManager.class));
                    assertSame(dataSource, manager.getDataSource());
                    var sessionFactory = context.getBean(SqlSessionFactory.class);
                    var sessionTemplate = context.getBean(SqlSessionTemplate.class);
                    assertSame(sessionFactory, sessionTemplate.getSqlSessionFactory());
                    var factoryBeanName = context.getBeanFactory().getBeanDefinition("sqlSessionFactory")
                            .getFactoryBeanName();
                    assertNotNull(factoryBeanName);
                    assertInstanceOf(MybatisAutoConfiguration.class, context.getBean(factoryBeanName));

                    var myBatis = sessionFactory.getConfiguration();
                    assertSame(dataSource, myBatis.getEnvironment().getDataSource());
                    assertEquals(Long.class, myBatis.getTypeAliasRegistry().resolveAlias("BIGINT"));
                    assertNotNull(context.getBean(UserMapper.class));
                    assertNotNull(context.getBean(AccountRecoveryMapper.class));
                    assertTrue(myBatis.hasStatement(UserMapper.class.getName() + ".selectByPrimaryKey"));
                    assertTrue(myBatis.hasStatement(AccountRecoveryMapper.class.getName() + ".findByAddress"));

                    var definition = context.getBean("transactionDefinition", DefaultTransactionDefinition.class);
                    assertEquals(TransactionDefinition.PROPAGATION_REQUIRED, definition.getPropagationBehavior());
                    assertEquals(TransactionDefinition.ISOLATION_READ_COMMITTED, definition.getIsolationLevel());
                    assertFalse(definition.isReadOnly());
                    var status = manager.getTransaction(definition);
                    try {
                        Connection connection = DataSourceUtils.getConnection(dataSource);
                        try {
                            assertEquals(Connection.TRANSACTION_READ_COMMITTED, connection.getTransactionIsolation());
                        } finally {
                            DataSourceUtils.releaseConnection(connection, dataSource);
                        }
                    } finally {
                        manager.rollback(status);
                    }
                    try (Connection connection = dataSource.getConnection()) {
                        assertEquals(Connection.TRANSACTION_REPEATABLE_READ, connection.getTransactionIsolation());
                    }
                });
    }

    /**
     * BMIマスター用のキャッシュ名と値の保持を確認する。
     */
    @Test
    void exposesBmiCache() {
        var caches = assertInstanceOf(SimpleCacheManager.class, new DbConfig().cacheManager());
        caches.initializeCaches();
        var bmi = caches.getCache("bmiRangeMt");
        assertNotNull(bmi);
        bmi.put("range", "normal");
        assertEquals("normal", bmi.get("range", String.class));
    }
}
