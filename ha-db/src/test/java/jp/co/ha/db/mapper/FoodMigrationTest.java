package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.mysql.MySQLContainer;

/**
 * 運動記録まで適用した専用 DB に食品マスタを追加し、既存データの保持を検証する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class FoodMigrationTest {

    /** 再適用でも既存の実行履歴・種目と初回の公開管理行が変化しないことを確認する。 */
    @Test
    void migratesExistingSchemaOnce() {
        try (var mysql = new MySQLContainer("mysql:9.7.4")) {
            mysql.start();
            var source = new UnpooledDataSource(mysql.getDriverClassName(), mysql.getJdbcUrl(),
                    mysql.getUsername(), mysql.getPassword());
            Flyway.configure().dataSource(source).target("1.0.10").load().migrate();
            var jdbc = new JdbcTemplate(source);
            jdbc.update("INSERT INTO BATCH_JOB_INSTANCE (JOB_INSTANCE_ID, JOB_NAME) VALUES (77, 'fixture')");
            jdbc.update("""
                    INSERT INTO BATCH_JOB_EXECUTION (JOB_EXECUTION_ID, JOB_INSTANCE_ID, CREATE_TIME, STATUS)
                    VALUES (81, 77, CURRENT_TIMESTAMP, 'COMPLETED')
                    """);
            String exercises = "SELECT * FROM EXERCISE_MT ORDER BY SEQ_EXERCISE_ID";
            var before = jdbc.queryForList(exercises);
            assertFalse(before.isEmpty());
            var migration = Flyway.configure().dataSource(source).target("1.0.11").load();
            assertEquals(1, migration.migrate().migrationsExecuted);
            migration.validate();
            assertEquals(0, migration.migrate().migrationsExecuted);
            assertEquals(before, jdbc.queryForList(exercises));
            assertEquals("COMPLETED", jdbc.queryForObject("""
                    SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_INSTANCE_ID = 77 AND JOB_EXECUTION_ID = 81
                    """, String.class));
            assertEquals(0L, jdbc.queryForObject("""
                    SELECT GENERATION FROM FOOD_PUBLICATION
                    WHERE VERSION_ID IS NULL AND ACTIVE_IMPORT_ID IS NULL AND MAX_UPDATED_ON IS NULL
                    """, Long.class));
        }
    }
}
