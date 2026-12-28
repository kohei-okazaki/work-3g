package jp.co.ha.batch;

import static org.junit.jupiter.api.Assertions.*;

import java.time.DateTimeException;
import java.util.UUID;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import jp.co.ha.batch.analysis.DailyApiLogReader;
import jp.co.ha.batch.analysis.DailyHealthInfoReader;
import jp.co.ha.batch.analysis.DailyUserReader;
import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.batch.healthInfoMigrate.HealthInfoMigrateReader;
import jp.co.ha.batch.monthlyHealthInfoSummary.MonthlyHealthInfoSummaryReader;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * 本番のページングSQLをテスト専用のインメモリDBで実行し、抽出範囲と再開位置を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoReaderTest {

    /** ページ境界を一件ごとに作る設定。 */
    private BatchProperties properties;
    /** テストケースごとに分離した接続先。 */
    private JdbcTemplate jdbc;
    /** バッチの抽出に使うマッパーを登録するファクトリ。 */
    private SqlSessionFactory factory;

    /**
     * 月初・閏日・翌月初と削除済みの行を用意する。
     *
     * @throws Exception
     *     マッパーの初期化に失敗した場合
     */
    @org.junit.jupiter.api.BeforeEach
    void prepare() throws Exception {
        properties = new BatchProperties();
        jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa",
                ""));
        properties.setHealthInfoMigrate(new BatchProperties.HealthInfoMigrate());
        properties.setMonthlyHealthInfoSummary(
                new BatchProperties.MonthlyHealthInfoSummary());
        properties.setDailyHealthInfoAnalysis(
                new BatchProperties.DailyHealthInfoAnalysis());
        properties.setDailyUserAnalysis(new BatchProperties.DailyUserAnalysis());
        properties.getHealthInfoMigrate().setExecPerpageCount(1);
        properties.getMonthlyHealthInfoSummary().setExecPerpageCount(1);
        properties.getDailyHealthInfoAnalysis().setExecPerpageCount(1);
        properties.getDailyUserAnalysis().setExecPerpageCount(1);
        var bean = new SqlSessionFactoryBean();
        bean.setDataSource(jdbc.getDataSource());
        factory = bean.getObject();
        factory.getConfiguration().addMapper(HealthInfoMapper.class);
        jdbc.execute(
                """
                        CREATE TABLE HEALTH_INFO (SEQ_HEALTH_INFO_ID BIGINT PRIMARY KEY, SEQ_USER_ID BIGINT,
                            HEIGHT DECIMAL, WEIGHT DECIMAL, BMI DECIMAL, STANDARD_WEIGHT DECIMAL,
                            BODY_FAT_PERCENTAGE DECIMAL(5,3), MUSCLE_MASS DECIMAL(6,3),
                            WAIST_CIRCUMFERENCE DECIMAL(6,3),
                            HEALTH_INFO_REG_DATE TIMESTAMP, SEQ_BMI_RANGE_MT_ID BIGINT,
                            UPDATE_DATE TIMESTAMP, REG_DATE TIMESTAMP, DELETE_FLAG BOOLEAN)
                        """);
        jdbc.update(
                """
                        INSERT INTO HEALTH_INFO (SEQ_HEALTH_INFO_ID, HEALTH_INFO_REG_DATE, DELETE_FLAG) VALUES
                        (1, '2024-01-31 23:59:59', false), (2, '2024-02-01 00:00:00', false),
                        (3, '2024-02-29 00:00:00', false), (4, '2024-02-29 12:00:00', true),
                        (5, '2024-02-29 23:59:59', false), (6, '2024-03-01 00:00:00', false)
                        """);
    }

    /** インメモリDBをテスト終了時に解放する。 */
    @org.junit.jupiter.api.AfterEach
    void shutdown() {
        jdbc.execute("SHUTDOWN");
    }

    /**
     * 日次APIログを登録日時・IDの順で1件ずつ読み、削除行と翌日の行を除く。
     *
     * @throws Exception
     *     ページの読み込みに失敗した場合
     */
    @Test
    void dailyApiLogsFollowRegistrationOrderAcrossPages() throws Exception {
        properties.setDailyApiLogAnalysis(new BatchProperties.DailyApiLogAnalysis());
        properties.getDailyApiLogAnalysis().setExecPerpageCount(1);
        factory.getConfiguration().addMapper(ApiLogMapper.class);
        jdbc.execute("""
                CREATE TABLE API_LOG (SEQ_API_LOG_ID BIGINT PRIMARY KEY, TRANSACTION_ID VARCHAR,
                    HTTP_METHOD VARCHAR, URL VARCHAR, BODY VARCHAR, REQUEST_DATE TIMESTAMP,
                    HTTP_STATUS INT, RESPONSE_DATE TIMESTAMP, REG_DATE TIMESTAMP, DELETE_FLAG BOOLEAN)
                """);
        jdbc.update("""
                INSERT INTO API_LOG (SEQ_API_LOG_ID, REG_DATE, DELETE_FLAG) VALUES
                (1, '2024-02-29 23:59:59', false), (2, '2024-02-29 00:00:00', false),
                (3, '2024-02-29 12:00:00', true), (4, '2024-03-01 00:00:00', false),
                (5, '2024-02-29 00:00:00', false)
                """);
        var reader = new DailyApiLogReader(factory, "20240229", properties);
        try {
            reader.open(new ExecutionContext());
            assertEquals(2L, reader.read().getSeqApiLogId());
            assertEquals(5L, reader.read().getSeqApiLogId());
            assertEquals(1L, reader.read().getSeqApiLogId());
            assertNull(reader.read());
        } finally {
            reader.close();
        }
    }

    /**
     * 日次ユーザ抽出のクエリIDで改名後の表を読み、削除行を除いてページをまたぐ。
     *
     * @throws Exception
     *     ページの読み込みに失敗した場合
     */
    @Test
    void dailyUsersReadActiveDashboardUsersAcrossPages() throws Exception {
        factory.getConfiguration().addMapper(DashboardUserInfoMapper.class);
        jdbc.execute("""
                CREATE TABLE DASHBOARD_USER_INFO (SEQ_USER_ID BIGINT PRIMARY KEY, PASSWORD VARCHAR,
                    DELETE_FLAG BOOLEAN, PASSWORD_EXPIRE DATE, REMARKS VARCHAR,
                    MAIL_ADDRESS VARCHAR, REG_DATE TIMESTAMP, UPDATE_DATE TIMESTAMP,
                    GENDER_TYPE INT, BIRTH_DATE DATE)
                """);
        jdbc.execute("""
                CREATE TABLE HEALTH_INFO_FILE_SETTING (SEQ_USER_ID BIGINT PRIMARY KEY, HEADER_FLAG BOOLEAN,
                    FOOTER_FLAG BOOLEAN, MASK_FLAG BOOLEAN, ENCLOSURE_CHAR_FLAG BOOLEAN)
                """);
        jdbc.execute("""
                CREATE TABLE USER_HEALTH_GOAL (SEQ_HEALTH_GOAL_ID BIGINT PRIMARY KEY, SEQ_USER_ID BIGINT,
                    WEIGHT DECIMAL, BODY_FAT_PERCENTAGE DECIMAL(5,3), MUSCLE_MASS DECIMAL(6,3),
                    WAIST_CIRCUMFERENCE DECIMAL(6,3), DELETE_FLAG BOOLEAN)
                """);
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, DELETE_FLAG) VALUES (3, FALSE), (2, TRUE), (1, FALSE)
                """);
        var reader = new DailyUserReader(factory, "20240229", properties);
        try {
            reader.open(new ExecutionContext());
            assertEquals(1L, reader.read().getSeqUserId());
            assertEquals(3L, reader.read().getSeqUserId());
            assertNull(reader.read());
        } finally {
            reader.close();
        }
    }

    /**
     * 閏月の両端を含め、前後の月と削除行を除く。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void monthlyRange() throws Exception {
        jdbc.update("""
                UPDATE HEALTH_INFO SET BODY_FAT_PERCENTAGE = 19.125, MUSCLE_MASS = 31, WAIST_CIRCUMFERENCE = 75
                WHERE SEQ_HEALTH_INFO_ID = 2
                """);
        var reader = new MonthlyHealthInfoSummaryReader(factory, "202402", properties);
        try {
            reader.open(new ExecutionContext());
            var first = reader.read();
            assertEquals(2L, first.getSeqHealthInfoId());
            assertEquals("19.125", first.getBodyFatPercentage().toPlainString());
            assertEquals("31.000", first.getMuscleMass().toPlainString());
            assertEquals("75.000", first.getWaistCircumference().toPlainString());
            assertEquals(3L, reader.read().getSeqHealthInfoId());
            assertEquals(5L, reader.read().getSeqHealthInfoId());
            assertNull(reader.read());
        } finally {
            reader.close();
        }
    }

    /**
     * 確定済みの明細を飛ばし、未確定の明細から再開する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void restartFromCheckpoint() throws Exception {
        var checkpoint = new ExecutionContext();
        var reader = new HealthInfoMigrateReader(factory, "20240229", properties);
        try {
            reader.open(checkpoint);
            assertEquals(3L, reader.read().getSeqHealthInfoId());
            reader.update(checkpoint);
            assertEquals(5L, reader.read().getSeqHealthInfoId());
        } finally {
            reader.close();
        }
        reader = new HealthInfoMigrateReader(factory, "20240229", properties);
        try {
            reader.open(checkpoint);
            assertEquals(5L, reader.read().getSeqHealthInfoId());
            assertNull(reader.read());
        } finally {
            reader.close();
        }
    }

    /**
     * 新規実行では同じ対象日の先頭から再取得する。
     *
     * @throws Exception
     *     読み込みに失敗した場合
     */
    @Test
    void startsFromFirstRowOnNewExecution() throws Exception {
        for (int run = 0; run < 2; run++) {
            var reader = new HealthInfoMigrateReader(factory, "20240201", properties);
            try {
                reader.open(new ExecutionContext());
                assertEquals(2L, reader.read().getSeqHealthInfoId());
                assertNull(reader.read());
            } finally {
                reader.close();
            }
        }
    }

    /**
     * 日次分析では指定日だけを時刻の両端を含めて取得する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void dailyRange() throws Exception {
        var reader = new DailyHealthInfoReader(factory, "20240229", properties);
        try {
            reader.open(new ExecutionContext());
            assertEquals(3L, reader.read().getSeqHealthInfoId());
            assertEquals(5L, reader.read().getSeqHealthInfoId());
            assertNull(reader.read());
        } finally {
            reader.close();
        }
    }

    /**
     * 対象のない日は最初から終了する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void emptyDay() throws Exception {
        var reader = new DailyHealthInfoReader(factory, "20240228", properties);
        try {
            reader.open(new ExecutionContext());
            assertNull(reader.read());
        } finally {
            reader.close();
        }
    }

    /**
     * 日付を使用する処理だけが不正な年月日を拒否する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void invalidDates() throws Exception {
        assertThrows(DateTimeException.class,
                () -> new DailyHealthInfoReader(factory, "20230229", properties));
        assertThrows(DateTimeException.class,
                () -> new HealthInfoMigrateReader(factory, "20230229", properties));
        assertThrows(DateTimeException.class,
                () -> new MonthlyHealthInfoSummaryReader(factory, "202413", properties));
        var users = new DailyUserReader(factory, "invalid", properties);
        try {
            assertFalse(users.useRange());
            assertEquals(1, users.getPageSize());
        } finally {
            users.close();
        }
    }
}
