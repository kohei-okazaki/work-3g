package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.mysql.MySQLContainer;

/**
 * 食事履歴移行済みの利用者を保ち、同意・予算を付与せずに分析用の表を追加する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class AiHealthAnalysisMigrationTest {

    /** 既存利用者は未同意のままで、再適用しても全体の実行枠は一つだけとなる。 */
    @Test
    void migratesWithoutGrantingConsentOrBudget() {
        try (var mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1")) {
            mysql.start();
            var source = new UnpooledDataSource(mysql.getDriverClassName(), mysql.getJdbcUrl(),
                    mysql.getUsername(), mysql.getPassword());
            Flyway.configure().dataSource(source).target("1.0.17").load().migrate();
            var jdbc = new JdbcTemplate(source);
            jdbc.update("""
                    INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                        REG_DATE, UPDATE_DATE) VALUES (71, 'fixture', 'fixture@example.invalid', '2099-01-01', NOW(), NOW())
                    """);
            var migration = Flyway.configure().dataSource(source).target("1.0.18").load();
            assertEquals(1, migration.migrate().migrationsExecuted);
            migration.validate();
            assertEquals(0, migration.migrate().migrationsExecuted);
            assertEquals(8, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME LIKE 'AI_HEALTH_ANALYSIS%'
                    """, Integer.class));
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM DASHBOARD_USER_INFO U LEFT JOIN AI_HEALTH_ANALYSIS_CONSENT C USING (SEQ_USER_ID)
                    WHERE U.SEQ_USER_ID = 71 AND U.DELETE_FLAG = FALSE AND C.SEQ_USER_ID IS NULL
                    """, Integer.class));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS_MONTH", Integer.class));
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS_SLOT WHERE SLOT_NO = 1 AND ANALYSIS_ID IS NULL
                    """, Integer.class));
        }
    }
}
