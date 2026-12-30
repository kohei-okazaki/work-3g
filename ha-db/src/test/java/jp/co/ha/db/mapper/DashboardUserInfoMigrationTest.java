package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;

import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.mysql.MySQLContainer;

/**
 * 一般利用者の物理名変更を移行直前の MySQL スキーマと既存行で検証する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class DashboardUserInfoMigrationTest {

    /** 改名とAPIキーの移行を適用し、定義・既存行・関連行・採番と新 Mapper からの読み書きを確認する。 */
    @Test
    void preservesExistingUsersAndSequence() {
        try (var mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1")) {
            mysql.start();
            var source = new UnpooledDataSource(mysql.getDriverClassName(), mysql.getJdbcUrl(),
                    mysql.getUsername(), mysql.getPassword());
            Flyway.configure().dataSource(source).target(MigrationVersion.fromVersion("1.0.5"))
                    .load().migrate();
            var jdbc = new JdbcTemplate(source);
            jdbc.update("""
                    INSERT INTO `USER` (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, DELETE_FLAG,
                        PASSWORD_EXPIRE, API_KEY, REG_DATE, UPDATE_DATE, RECOVERY_VERSION)
                    VALUES (7, 'fixture', 'active@example.invalid', FALSE, '2099-01-01', 'fixture-a', NOW(), NOW(), 3),
                           (8, 'fixture', 'deleted@example.invalid', TRUE, '2099-01-01', 'fixture-b', NOW(), NOW(), 1)
                    """);
            jdbc.update("""
                    INSERT INTO USER_HEALTH_GOAL (SEQ_USER_ID, WEIGHT, REG_DATE, UPDATE_DATE)
                    VALUES (7, 60.125, NOW(), NOW())
                    """);
            // MAX(SEQ_USER_ID) + 1 と異なる次回値を使い、採番の初期化も検出する。
            jdbc.execute("ALTER TABLE `USER` AUTO_INCREMENT = 100");
            var rows = jdbc.queryForList("SELECT * FROM `USER` ORDER BY SEQ_USER_ID");
            String ddl = jdbc.queryForMap("SHOW CREATE TABLE `USER`").get("Create Table").toString();

            var flyway = Flyway.configure().dataSource(source).target(MigrationVersion.fromVersion("1.0.6")).load();
            assertEquals(1, flyway.migrate().migrationsExecuted);
            flyway.validate();
            assertEquals(0, flyway.migrate().migrationsExecuted);
            assertEquals(0, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'USER'
                    """, Integer.class));
            assertEquals(ddl.replace("`USER`", "`DASHBOARD_USER_INFO`"),
                    jdbc.queryForMap("SHOW CREATE TABLE DASHBOARD_USER_INFO").get("Create Table"));
            assertTrue(rows.equals(jdbc.queryForList("SELECT * FROM DASHBOARD_USER_INFO ORDER BY SEQ_USER_ID")),
                    "改名前後で利用者の行数または保存値が異なる");

            jdbc.update("""
                    INSERT INTO HEALTH_INFO (SEQ_USER_ID, HEIGHT, WEIGHT, BMI, STANDARD_WEIGHT,
                        HEALTH_INFO_REG_DATE, SEQ_BMI_RANGE_MT_ID, REG_DATE, UPDATE_DATE)
                    VALUES (7, 170, 64, 22, 63, NOW(), 1, NOW(), NOW())
                    """);
            // 旧キー列を廃止し、利用者と採番は引き継ぐ。
            Flyway.configure().dataSource(source).load().migrate();
            assertEquals(0, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'DASHBOARD_USER_INFO'
                      AND COLUMN_NAME = 'API_KEY'
                    """, Integer.class));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM HEALTH_API_KEY", Integer.class));

            for (String table : java.util.List.of("HEALTH_INFO", "USER_HEALTH_GOAL")) {
                assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM " + table
                        + " WHERE BODY_FAT_PERCENTAGE IS NULL AND MUSCLE_MASS IS NULL AND WAIST_CIRCUMFERENCE IS NULL",
                        Integer.class));
            }
            assertThrows(org.springframework.dao.DataAccessException.class,
                    () -> jdbc.update("UPDATE HEALTH_INFO SET MUSCLE_MASS = 65 WHERE SEQ_USER_ID = 7"));
            var configuration = new Configuration(new Environment("test", new JdbcTransactionFactory(), source));
            configuration.addMapper(DashboardUserInfoMapper.class);
            configuration.addMapper(HealthApiKeyMapper.class);
            try (var session = new SqlSessionFactoryBuilder().build(configuration).openSession()) {
                var mapper = session.getMapper(DashboardUserInfoMapper.class);
                assertEquals(new BigDecimal("60.125"), mapper.findActiveDetail(7L).getGoalWeight());
                assertNull(mapper.findActiveById(8L));
                var user = mapper.findActiveById(7L);
                user.setRemarks("updated");
                assertEquals(1, mapper.updateByPrimaryKeySelective(user));
                assertEquals("updated", mapper.findActiveById(7L).getRemarks());
                assertEquals(3L, mapper.findCurrentVersion(7L));
                user.setSeqUserId(null);
                user.setMailAddress("new@example.invalid");
                assertEquals(1, mapper.insert(user));
                assertEquals(100L, user.getSeqUserId());

                var keys = session.getMapper(HealthApiKeyMapper.class);
                byte[] external = new byte[32];
                byte[] temporary = new byte[32];
                temporary[0] = 1;
                assertEquals(0, keys.insert(8L, external, true, false, false));
                assertEquals(1, keys.insert(7L, external, true, false, false));
                assertEquals("00".repeat(32), keys.findExternalDigest(7L));
                assertNull(keys.findNutritionDigest(7L));
                assertNull(keys.findExternalDigest(100L));
                assertEquals(0, keys.revokeExternal(100L));
                assertEquals(1, keys.insert(7L, temporary, false, false, false));
                assertEquals(0, keys.consumeRegistration(100L, temporary));
                assertEquals(0, keys.consumeRegistration(7L, external));
                assertEquals(1, keys.consumeRegistration(7L, temporary));
                assertEquals(0, keys.consumeRegistration(7L, temporary));
                assertEquals(1, keys.insert(7L, temporary, false, false, false));
                assertEquals(1, keys.revokeExternal(7L));
                assertEquals(1, keys.insert(7L, external, true, false, true));
                assertEquals("00".repeat(32), keys.findNutritionDigest(7L));
                assertNull(keys.findWorkoutDigest(7L));
                assertNull(keys.findNutritionDigest(100L));
                assertEquals(1, mapper.resetPassword(7L, 3L, "updated-fixture"));
                assertNull(keys.findNutritionDigest(7L));
                assertNull(keys.findExternalDigest(7L));
                assertEquals(0, keys.consumeRegistration(7L, temporary));
                assertEquals(1, keys.revokeExternal(7L));
                assertEquals(1, keys.insert(7L, external, true, false, true));
                session.commit();
                jdbc.update("UPDATE HEALTH_API_KEY SET EXPIRES_AT = UTC_TIMESTAMP(6) WHERE SEQ_USER_ID = 7");
                assertNull(keys.findExternalDigest(7L));
                assertEquals(0, keys.consumeRegistration(7L, temporary));
                assertNull(keys.findNutritionDigest(7L));
                assertEquals(2, keys.deleteExpired());

                // 削除を取り消しても、削除前の認証世代のキーは復活しない。
                assertEquals(1, keys.insert(100L, external, true, false, false));
                assertEquals("00".repeat(32), keys.findExternalDigest(100L));
                user.setDeleteFlag(true);
                assertEquals(1, mapper.updateByPrimaryKeySelective(user));
                assertNull(keys.findExternalDigest(100L));
                user.setDeleteFlag(false);
                assertEquals(1, mapper.updateByPrimaryKeySelective(user));
                assertNull(keys.findExternalDigest(100L));
            }
        }
    }
}
