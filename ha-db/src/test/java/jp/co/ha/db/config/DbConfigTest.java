package jp.co.ha.db.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.transaction.TransactionDefinition;

import jp.co.ha.common.db.JdbcProperties;

/**
 * 共通データソースとMyBatis、トランザクション、マスターキャッシュの接続を検証する。
 *
 * @version 1.0.0
 */
public class DbConfigTest {

    /**
     * JDBC接続設定を解決し、MyBatisとトランザクションで同じデータソースを使うことを確認する。
     *
     * @throws Exception
     *     データソースの終了またはMyBatis構築に失敗した場合
     */
    @Test
    void sharesDataSourceAfterResolvingJdbcPlaceholders() throws Exception {
        DbConfig config = new DbConfig();
        MockEnvironment environment = new MockEnvironment().withProperty("test.db", "ha");
        JdbcProperties properties = new JdbcProperties("org.h2.Driver",
                "jdbc:h2:mem:${test.db}", "test-user", "test-password");

        try (var source = config.dataSource(properties, environment)) {
            assertEquals("jdbc:h2:mem:ha", source.getUrl());
            assertEquals("test-user", source.getUserName());
            var transaction = assertInstanceOf(DataSourceTransactionManager.class,
                    config.transactionManager(source));
            assertSame(source, transaction.getDataSource());
            var myBatis = config.sqlSessionFactory(source).getConfiguration();
            assertSame(source, myBatis.getEnvironment().getDataSource());
            assertEquals(Long.class, myBatis.getTypeAliasRegistry().resolveAlias("BIGINT"));
        }
    }

    /**
     * 登録可能なトランザクションの設定とBMIマスター用キャッシュ名を確認する。
     */
    @Test
    void usesReadCommittedAndExposesBmiCache() {
        DbConfig config = new DbConfig();
        var definition = config.transactionDefinition();
        assertEquals(TransactionDefinition.PROPAGATION_REQUIRED, definition.getPropagationBehavior());
        assertEquals(TransactionDefinition.ISOLATION_READ_COMMITTED, definition.getIsolationLevel());
        assertFalse(definition.isReadOnly());

        var caches = assertInstanceOf(SimpleCacheManager.class, config.cacheManager());
        caches.initializeCaches();
        var bmi = caches.getCache("bmiRangeMt");
        assertNotNull(bmi);
        bmi.put("range", "normal");
        assertEquals("normal", bmi.get("range", String.class));
    }
}
