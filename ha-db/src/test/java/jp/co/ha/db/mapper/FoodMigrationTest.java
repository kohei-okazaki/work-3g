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

    /** 再適用でも既存の実行履歴・種目・初回の公開管理行を保ち、既存キーの権限を広げない。 */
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
            jdbc.update("""
                    INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                        REG_DATE, UPDATE_DATE, RECOVERY_VERSION)
                    VALUES (71, 'fixture', 'test@example.invalid', '2099-01-01', NOW(), NOW(), 1)
                    """);
            jdbc.update("""
                    INSERT INTO HEALTH_API_KEY (KEY_DIGEST, SEQ_USER_ID, RECOVERY_VERSION, EXTERNAL_KEY,
                        EXPIRES_AT, WORKOUT_ALLOWED)
                    VALUES (UNHEX(REPEAT('11', 32)), 71, 1, TRUE, '2099-01-01', TRUE),
                           (UNHEX(REPEAT('22', 32)), 71, 1, NULL, '2099-01-01', FALSE)
                    """);
            var permission = Flyway.configure().dataSource(source).target("1.0.12").load();
            assertEquals(1, permission.migrate().migrationsExecuted);
            permission.validate();
            assertEquals(0, permission.migrate().migrationsExecuted);
            var meals = Flyway.configure().dataSource(source).target("1.0.13").load();
            assertEquals(1, meals.migrate().migrationsExecuted);
            meals.validate();
            assertEquals(0, meals.migrate().migrationsExecuted);
            var goals = Flyway.configure().dataSource(source).target("1.0.14").load();
            assertEquals(1, goals.migrate().migrationsExecuted);
            goals.validate();
            assertEquals(0, goals.migrate().migrationsExecuted);
            String insert = """
                    INSERT INTO FOOD_IMPORT_HISTORY
                      (REQUEST_ID, JOB_EXECUTION_ID, BUCKET_NAME, OBJECT_KEY, FILE_NAME, TARGET_DATE)
                    VALUES (?, 81, ?, ?, 'main.xlsx', '2026-12-22')
                    """;
            jdbc.update(insert, "local", null, null);
            jdbc.update("""
                    INSERT INTO FOOD_IMPORT_HISTORY
                      (REQUEST_ID, JOB_EXECUTION_ID, BUCKET_NAME, OBJECT_KEY, S3_VERSION_ID, FILE_NAME, TARGET_DATE)
                    VALUES ('previous', 81, 'bucket', 'key', 'old', 'main.xlsx', '2026-12-22')
                    """);
            String history = """
                    SELECT IMPORT_ID, REQUEST_ID, JOB_EXECUTION_ID, BUCKET_NAME, OBJECT_KEY, FILE_NAME, TARGET_DATE
                    FROM FOOD_IMPORT_HISTORY ORDER BY IMPORT_ID
                    """;
            var existing = jdbc.queryForList(history);
            assertThrows(org.springframework.dao.DataAccessException.class,
                    () -> jdbc.update(insert, "current", "bucket", "key"));
            var current = Flyway.configure().dataSource(source).target("1.0.15").load();
            assertEquals(1, current.migrate().migrationsExecuted);
            current.validate();
            assertEquals(0, current.migrate().migrationsExecuted);
            var refresh = Flyway.configure().dataSource(source).target("1.0.16").load();
            assertEquals(1, refresh.migrate().migrationsExecuted);
            refresh.validate();
            assertEquals(0, refresh.migrate().migrationsExecuted);
            assertEquals(existing, jdbc.queryForList(history));
            assertEquals(java.util.List.of("UK_FOOD_CURRENT"), jdbc.queryForList("""
                    SELECT DISTINCT INDEX_NAME FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('FOOD_VERSION', 'FOOD_IMPORT_HISTORY')
                      AND NON_UNIQUE = 0 AND INDEX_NAME IN ('UK_FOOD_CURRENT','UK_FOOD_REVISION','UK_FOOD_SUCCESS')
                    """, String.class));
            assertEquals(0, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FOOD_IMPORT_HISTORY'
                      AND COLUMN_NAME = 'S3_VERSION_ID'
                    """, Integer.class));
            assertEquals(1, jdbc.update(insert, "current", "bucket", "key"));
            assertThrows(org.springframework.dao.DataAccessException.class,
                    () -> jdbc.update(insert, "no-key", "bucket", null));
            assertThrows(org.springframework.dao.DataAccessException.class,
                    () -> jdbc.update(insert, "no-bucket", null, "key"));
            assertThrows(org.springframework.dao.DataAccessException.class,
                    () -> jdbc.update(insert, "blank-key", "bucket", " "));
            assertThrows(org.springframework.dao.DataAccessException.class,
                    () -> jdbc.update(insert, "blank-bucket", " ", "key"));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM NUTRITION_GOAL", Integer.class));
            jdbc.update("INSERT INTO NUTRITION_GOAL (SEQ_USER_ID, EFFECTIVE_FROM) VALUES (71, '2024-01-01')");
            for (String value : java.util.List.of("ENERGY_KCAL = 0", "PROTEIN_G = 0", "FAT_G = -1", "CARBOHYDRATE_G = 0")) {
                assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.update(
                        "UPDATE NUTRITION_GOAL SET " + value + " WHERE SEQ_USER_ID = 71"));
            }
            assertEquals(4, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE()
                      AND TABLE_NAME IN ('MEAL', 'MEAL_DETAIL', 'MEAL_NUTRITION', 'FAVORITE_FOOD')
                    """, Integer.class));
            assertEquals(2, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM HEALTH_API_KEY
                    WHERE SEQ_USER_ID = 71 AND NOT NUTRITION_ALLOWED AND WORKOUT_ALLOWED = (EXTERNAL_KEY IS TRUE)
                    """, Integer.class));
            assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.update("""
                    UPDATE HEALTH_API_KEY SET NUTRITION_ALLOWED = TRUE WHERE EXTERNAL_KEY IS NULL
                    """));
        }
    }
}
