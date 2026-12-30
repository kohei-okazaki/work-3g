package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.db.condition.CompositeHealthInfoKey;
import jp.co.ha.db.condition.HealthInfoCountCondition;
import jp.co.ha.db.condition.HealthInfoPeriodCondition;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.CustomJobData;
import jp.co.ha.db.dto.DailyMeasurement;
import jp.co.ha.db.dto.RecentApiError;
import jp.co.ha.db.dto.RecentInquiry;
import jp.co.ha.db.dto.RecentJobExecution;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;

/**
 * Flywayで構築した専用MySQLで採番、明細、集計、問い合わせ一覧と回復メールのSQLを検証する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class MapperMySqlTest {

    /** このクラスだけで利用する空のMySQL。 */
    private static MySQLContainer mysql;
    /** テスト専用DBに接続するセッションファクトリ。 */
    private static SqlSessionFactory factory;
    /** 各テストのトランザクションを保持するセッション。 */
    private SqlSession session;

    /** コンテナの接続先にのみマイグレーションを適用する。 */
    @BeforeAll
    static void startDatabase() {
        mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1");
        mysql.start();
        var source = new UnpooledDataSource(mysql.getDriverClassName(),
                mysql.getJdbcUrl(),
                mysql.getUsername(), mysql.getPassword());
        Flyway.configure().dataSource(source).load().migrate();
        var configuration = new Configuration(
                new Environment("test", new JdbcTransactionFactory(), source));
        configuration.addMapper(ApiLogMapper.class);
        configuration.addMapper(HealthInfoMapper.class);
        configuration.addMapper(HealthInfoFileSettingMapper.class);
        configuration.addMapper(NewsInfoMapper.class);
        configuration.addMapper(RootLoginInfoMapper.class);
        configuration.addMapper(RootUserNoteInfoMapper.class);
        configuration.addMapper(RootUserRoleDetailMtMapper.class);
        configuration.addMapper(RootUserRoleMngMtMapper.class);
        configuration.addMapper(DashboardUserInfoMapper.class);
        configuration.addMapper(InquiryManagementMapper.class);
        configuration.addMapper(UserRecoveryMailRequestMapper.class);
        configuration.addMapper(BatchJobExecutionMapper.class);
        factory = new SqlSessionFactoryBuilder().build(configuration);
    }

    /** 専用コンテナの利用を終了する。 */
    @AfterAll
    static void stopDatabase() {
        mysql.stop();
    }

    /** テストごとに自動コミットを無効にする。 */
    @BeforeEach
    void openSession() {
        session = factory.openSession(false);
    }

    /** MyBatis が変更を検知しない JDBC の直接登録も含め、失敗時もテストデータを取り消す。 */
    @AfterEach
    void rollback() {
        try (var current = session) {
            current.rollback(true);
        }
    }

    /** S3保存と通知に渡す採番値が、それぞれ登録した行を指すことを確認する。 */
    @Test
    void returnsGeneratedNewsAndNoteIds() {
        var time = LocalDateTime.of(2026, 2, 1, 0, 0);
        var newsMapper = session.getMapper(NewsInfoMapper.class);
        var news = new NewsInfo();
        news.setS3Key("generated-news");
        news.setDeleteFlag(false);
        news.setRegDate(time);
        news.setUpdateDate(time);
        assertEquals(1, newsMapper.insert(news));
        assertNotNull(news.getSeqNewsInfoId());
        assertEquals(news.getS3Key(), newsMapper.findActiveById(news.getSeqNewsInfoId()).getS3Key());

        var noteMapper = session.getMapper(RootUserNoteInfoMapper.class);
        var note = new RootUserNoteInfo();
        note.setSeqRootLoginInfoId(1L);
        note.setTitle("test");
        note.setS3Key("generated-note");
        note.setDeleteFlag(false);
        note.setRegDate(time);
        note.setUpdateDate(time);
        assertEquals(1, noteMapper.insert(note));
        assertNotNull(note.getSeqRootUserNoteInfoId());
        assertEquals(note.getS3Key(),
                noteMapper.findActiveById(note.getSeqRootUserNoteInfoId()).getS3Key());
    }

    /**
     * 並行する2接続で連続登録しても採番値が混在せず、取り消し後は参照できない。
     *
     * @throws Exception
     *     並行登録に失敗した場合
     */
    @Test
    void isolatesGeneratedIdsAcrossTransactions() throws Exception {
        var barrier = new CyclicBarrier(2);
        HashSet<Long> ids = new HashSet<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> insertAdministrators("first", barrier));
            var second = executor.submit(() -> insertAdministrators("second", barrier));
            ids.addAll(first.get(30, TimeUnit.SECONDS));
            ids.addAll(second.get(30, TimeUnit.SECONDS));
        }
        assertEquals(4, ids.size());
        var mapper = session.getMapper(RootLoginInfoMapper.class);
        for (var id : ids) {
            assertNull(mapper.findActiveById(id));
        }
    }

    /**
     * 旧SQL IDに空条件を渡しても書き込めず、主キーを指定した部分更新だけが反映される。
     *
     * @throws SQLException
     *     更新後のお知らせをDBで確認できなかった場合
     */
    @Test
    void limitsNewsWritesToOnePrimaryKey() throws SQLException {
        var mapper = session.getMapper(NewsInfoMapper.class);
        var time = LocalDateTime.of(2026, 2, 1, 0, 0);
        for (long id : List.of(91001L, 91002L)) {
            var row = new NewsInfo();
            row.setSeqNewsInfoId(id);
            row.setS3Key("test-" + id);
            row.setDeleteFlag(false);
            row.setRegDate(time);
            row.setUpdateDate(time);
            assertEquals(1, mapper.insert(row));
            assertEquals(id, row.getSeqNewsInfoId());
        }

        var patch = new NewsInfo();
        patch.setDeleteFlag(true);
        var emptyGroup = Map.of("oredCriteria", List.of(Map.of("criteria", List.of())));
        var emptyList = Map.of("oredCriteria", List.of());
        String namespace = NewsInfoMapper.class.getName() + ".";
        for (var example : new Object[] { null, Map.of(), emptyGroup, emptyList }) {
            assertThrows(PersistenceException.class, () -> session.delete(namespace + "deleteByExample", example));
            HashMap<String, Object> params = new HashMap<>();
            params.put("row", patch);
            params.put("example", example);
            assertThrows(PersistenceException.class,
                    () -> session.update(namespace + "updateByExampleSelective", params));
        }
        assertEquals(0, mapper.updateByPrimaryKeySelective(patch));
        assertEquals(0, mapper.deleteByPrimaryKey(null));
        patch.setSeqNewsInfoId(91001L);
        assertFalse(mapper.findActiveById(91001L).getDeleteFlag());
        assertEquals(1, mapper.updateByPrimaryKeySelective(patch));
        assertNull(mapper.findActiveById(91001L));
        assertEquals(0L, mapper.countActive(91001L));
        try (var statement = session.getConnection().prepareStatement(
                "SELECT DELETE_FLAG, S3_KEY FROM NEWS_INFO WHERE SEQ_NEWS_INFO_ID = ?")) {
            statement.setLong(1, 91001L);
            try (var result = statement.executeQuery()) {
                assertTrue(result.next());
                assertTrue(result.getBoolean("DELETE_FLAG"));
                assertEquals("test-91001", result.getString("S3_KEY"));
            }
        }
        var other = new NewsInfo();
        other.setSeqNewsInfoId(91002L);
        mapper.updateByPrimaryKeySelective(other);
        assertFalse(mapper.findActiveById(91002L).getDeleteFlag());
        assertEquals("test-91002", mapper.findActiveById(91002L).getS3Key());
        assertEquals(1, mapper.deleteByPrimaryKey(91001L));
        assertEquals(0, mapper.deleteByPrimaryKey(91001L));
        assertEquals(1L, mapper.countActive(91002L));
    }

    /** BIGINTの最大値を含む主キーを正しく取得し、指定したユーザのファイル設定だけを更新する。 */
    @Test
    void findsAndUpdatesSettingsBySeqUserId() {
        var mapper = session.getMapper(HealthInfoFileSettingMapper.class);
        var row = new HealthInfoFileSetting();
        row.setHeaderFlag(false);
        row.setFooterFlag(false);
        row.setMaskFlag(false);
        row.setEnclosureCharFlag(false);
        row.setRegDate(LocalDateTime.of(2026, 2, 1, 0, 0));
        row.setUpdateDate(row.getRegDate());
        for (long id : List.of(91001L, 91002L, Long.MAX_VALUE)) {
            row.setSeqUserId(id);
            assertEquals(1, mapper.insert(row));
        }
        assertEquals(Long.MAX_VALUE, mapper.selectByPrimaryKey(Long.MAX_VALUE).getSeqUserId());
        var setting = mapper.selectByPrimaryKey(91001L);
        assertEquals(91001L, setting.getSeqUserId());
        setting.setHeaderFlag(true);
        assertEquals(1, mapper.updateByPrimaryKey(setting));
        assertTrue(mapper.selectByPrimaryKey(91001L).getHeaderFlag());
        assertFalse(mapper.selectByPrimaryKey(91002L).getHeaderFlag());
        assertNull(mapper.selectByPrimaryKey(null));
    }

    /**
     * 同じ管理者サイトユーザ権限管理マスタIDの権限明細はまとめて削除し、別の管理者サイトユーザ権限管理マスタIDの明細を残す。
     *
     * @throws SQLException
     *     削除後の権限明細を確認できない場合
     */
    @Test
    void deletesOnlyDetailsForTheSpecifiedRoleManagementId() throws SQLException {
        var mapper = session.getMapper(RootUserRoleDetailMtMapper.class);
        var time = LocalDateTime.of(2026, 2, 1, 0, 0);
        var row = new RootUserRoleDetailMt();
        row.setRegDate(time);
        row.setUpdateDate(time);
        for (long id : List.of(91001L, 91002L, 91003L)) {
            row.setSeqRootUserRoleDetailMtId(id);
            row.setSeqRootUserRoleMngMtId(id == 91003L ? 92002L : 92001L);
            row.setSeqRootRoleMtId(id);
            assertEquals(1, mapper.insert(row));
        }
        assertEquals(0, mapper.deleteByRoleManagementId(92003L));
        assertEquals(2, mapper.deleteByRoleManagementId(92001L));
        try (var statement = session.getConnection().createStatement();
                var remaining = statement.executeQuery("""
                        SELECT SEQ_ROOT_USER_ROLE_DETAIL_MT_ID, SEQ_ROOT_USER_ROLE_MNG_MT_ID
                        FROM ROOT_USER_ROLE_DETAIL_MT
                        WHERE SEQ_ROOT_USER_ROLE_DETAIL_MT_ID BETWEEN 91001 AND 91003
                        """)) {
            assertTrue(remaining.next());
            assertEquals(91003L, remaining.getLong(1));
            assertEquals(92002L, remaining.getLong(2));
            assertFalse(remaining.next());
        }
        assertEquals(0, mapper.deleteByRoleManagementId(92001L));
    }

    /** 任意列の読み書き、値の解除、所有者の不一致による更新拒否を確認する。 */
    @Test
    void savesAndClearsBodyComposition() {
        var mapper = session.getMapper(HealthInfoMapper.class);
        var row = measurement(1L, LocalDateTime.of(2024, 2, 29, 12, 0));
        row.setDeleteFlag(false);
        row.setHealthInfoRegDate(row.getRegDate());
        row.setBodyFatPercentage(new BigDecimal("12.345"));
        row.setMuscleMass(new BigDecimal("30.500"));
        row.setWaistCircumference(new BigDecimal("78.900"));
        mapper.insert(row);
        var key = new CompositeHealthInfoKey(row.getSeqHealthInfoId(), 1L);
        var saved = mapper.findActiveDetail(key);
        assertEquals(row.getBodyFatPercentage(), saved.bodyFatPercentage());
        assertEquals(row.getMuscleMass(), saved.muscleMass());
        assertEquals(row.getWaistCircumference(), saved.waistCircumference());
        row.setSeqUserId(2L);
        row.setMuscleMass(null);
        assertEquals(0, mapper.updateByPrimaryKeySelective(row));
        assertNull(mapper.findActiveDetail(new CompositeHealthInfoKey(row.getSeqHealthInfoId(), 2L)));
        row.setSeqUserId(1L);
        assertEquals(1, mapper.updateByPrimaryKeySelective(row));
        assertNull(mapper.findActiveDetail(key).muscleMass());
    }

    /** 同時刻の大きいIDが欠測でも補完せず、次の日の最終記録は同じ行の腹囲を採る。 */
    @Test
    void selectsAnalysisMeasurementsWithMatchingWaist() {
        var mapper = session.getMapper(HealthInfoMapper.class);
        var day = LocalDate.of(2024, 2, 29);
        var start = day.atStartOfDay();
        insertMeasurement(mapper, 1L, start.minusSeconds(1), false);
        for (var time : List.of(start, start.plusDays(1), start.plusDays(2).minusSeconds(1))) {
            var row = measurement(1L, time);
            row.setHealthInfoRegDate(time);
            row.setDeleteFlag(false);
            row.setWaistCircumference(new BigDecimal("80.125"));
            mapper.insert(row);
        }
        var winner = measurement(1L, start);
        winner.setHealthInfoRegDate(start);
        winner.setDeleteFlag(false);
        winner.setWeight(new BigDecimal("63.200"));
        mapper.insert(winner);
        insertMeasurement(mapper, 1L, start.plusHours(1), true);
        insertMeasurement(mapper, 2L, start.plusHours(2), false);
        insertMeasurement(mapper, 1L, start.plusDays(2), false);
        var rows = mapper.findAnalysisMeasurements(1L, day, day.plusDays(2));
        assertEquals(2, rows.size());
        assertEquals(winner.getSeqHealthInfoId(), rows.getFirst().seqHealthInfoId());
        assertEquals(winner.getWeight(), rows.getFirst().weight());
        assertNull(rows.getFirst().waistCircumference());
        assertEquals(start.plusDays(2).minusSeconds(1), rows.getLast().measuredAt());
        assertEquals(new BigDecimal("80.125"), rows.getLast().waistCircumference());
        assertTrue(mapper.findAnalysisMeasurements(1L, day, day).isEmpty());
    }

    /** 重なる期間・離れた期間で本人の日次最終値だけを返す。 */
    @Test
    void selectsLastDailyMeasurementInEitherRange() {
        var mapper = session.getMapper(HealthInfoMapper.class);
        var time = LocalDateTime.of(2024, 2, 29, 0, 0);
        var day = time.toLocalDate();
        insertMeasurement(mapper, 1L, time.minusMonths(2), false);
        insertMeasurement(mapper, 1L, time.minusDays(1), false);
        insertMeasurement(mapper, 1L, time, false);
        var last = measurement(1L, time);
        last.setWeight(new BigDecimal("61.125"));
        last.setHealthInfoRegDate(time);
        last.setDeleteFlag(false);
        mapper.insert(last);
        insertMeasurement(mapper, 1L, time.plusHours(1), true);
        insertMeasurement(mapper, 2L, time.plusHours(2), false);
        insertMeasurement(mapper, 1L, time.plusDays(1), false);
        var expected = new DailyMeasurement(day, last.getWeight(), new BigDecimal("21.000"));
        assertEquals(List.of(expected), mapper.findDailyMeasurements(1L, day, day.plusDays(1), day, day.plusDays(1)));
        var rows = mapper.findDailyMeasurements(1L, day, day.plusDays(1), day.minusMonths(2), day.minusMonths(1));
        assertEquals(2, rows.size());
        assertEquals(day.minusMonths(2), rows.getFirst().date());
        assertEquals(expected, rows.getLast());
        assertTrue(mapper.findDailyMeasurements(null, day, day.plusDays(1), day, day.plusDays(1)).isEmpty());
    }

    /**
     * 複数の利用者で期間の両端とID指定の組み合わせを確認する。<br>
     * 期間一覧でのみ利用者の省略を許し、件数検索と前回検索では本人の範囲を維持する。
     */
    @Test
    void distinguishesOptionalFiltersFromRequiredOwnership() {
        var mapper = session.getMapper(HealthInfoMapper.class);
        var from = LocalDateTime.of(2026, 3, 1, 0, 0);
        var to = from.plusDays(1);
        var first = insertMeasurement(mapper, 1L, from, false);
        var other = insertMeasurement(mapper, 2L, from.plusSeconds(1), false);
        insertMeasurement(mapper, 1L, to.minusSeconds(1), true);
        var last = insertMeasurement(mapper, 1L, to, false);
        var order = new SelectOptionBuilder().orderBy("SEQ_HEALTH_INFO_ID", SortType.ASC).build();
        var all = new HealthInfoPeriodCondition(null, from, to);
        assertEquals(List.of(first, other, last), mapper.findActiveInPeriod(all, order).stream()
                .map(HealthInfo::getSeqHealthInfoId).toList());
        assertEquals(0L, mapper.countActiveInPeriod(all));
        assertEquals(2L, mapper.countActiveInPeriod(new HealthInfoPeriodCondition(1L, from, to)));
        assertEquals(1L, mapper.countActiveInPeriod(new HealthInfoPeriodCondition(1L, to, to)));
        assertEquals(0L, mapper.countActiveInPeriod(new HealthInfoPeriodCondition(1L, to, from)));
        assertEquals(3L, mapper.countActive(new HealthInfoCountCondition(null, null)));
        assertEquals(2L, mapper.countActive(new HealthInfoCountCondition(null, 1L)));
        assertEquals(1L, mapper.countActive(new HealthInfoCountCondition(other, null)));
        assertEquals(0L, mapper.countActive(new HealthInfoCountCondition(other, 1L)));
        assertEquals(1L, mapper.countActive(new HealthInfoCountCondition(other, 2L)));
        assertEquals(List.of(first), mapper.findPreviousActiveBySeqUserId(last, 1L, order).stream()
                .map(HealthInfo::getSeqHealthInfoId).toList());
        assertTrue(mapper.findPreviousActiveBySeqUserId(first, 1L, order).isEmpty());
    }

    /** 健康情報の明細はID順、日別件数は日付順で、両方とも削除行と範囲外を除く。 */
    @Test
    void pagesHealthInfoAndCountsActiveRegistrations() {
        var mapper = session.getMapper(HealthInfoMapper.class);
        var from = LocalDateTime.of(2026, 2, 1, 0, 0);
        var to = from.plusDays(2).minusSeconds(1);
        var row = measurement(1L, from);
        for (var time : List.of(to, from.plusHours(1), from, from.plusHours(2), to.plusSeconds(1))) {
            row.setSeqHealthInfoId(null);
            row.setHealthInfoRegDate(time);
            row.setDeleteFlag(time.equals(from.plusHours(1)));
            assertEquals(1, mapper.insert(row));
            assertNotNull(row.getSeqHealthInfoId());
            var inserted = mapper.findActiveByIdAndUser(row.getSeqHealthInfoId(), 1L);
            if (row.getDeleteFlag()) {
                assertTrue(inserted.isEmpty());
            } else {
                assertEquals(time, inserted.getFirst().getHealthInfoRegDate());
            }
            assertTrue(mapper.findActiveByIdAndUser(row.getSeqHealthInfoId(), 2L).isEmpty());
            assertTrue(mapper.findActiveByIdAndUser(row.getSeqHealthInfoId(), null).isEmpty());
            assertTrue(mapper.findActiveByIdAndUser(null, 1L).isEmpty());
        }
        var key = new CompositeHealthInfoKey(row.getSeqHealthInfoId(), row.getSeqUserId());
        assertEquals(row.getSeqHealthInfoId(), mapper.findActiveDetail(key).seqHealthInfoId());
        assertNull(mapper.findActiveDetail(new CompositeHealthInfoKey(row.getSeqHealthInfoId(), 2L)));
        var options = new SelectOptionBuilder().orderBy("HEALTH_INFO_REG_DATE", SortType.ASC)
                .orderBy("SEQ_HEALTH_INFO_ID", SortType.DESC);
        assertTrue(mapper.findActiveBySeqUserId(1L, options.limit(0).build()).isEmpty());
        assertEquals(List.of(from, from.plusHours(2)), mapper.findActiveBySeqUserId(1L, options.limit(2).build())
                .stream().map(HealthInfo::getHealthInfoRegDate).toList());
        var period = new HealthInfoPeriodCondition(1L, from, to);
        assertEquals(3L, mapper.countActiveInPeriod(period));
        assertEquals(List.of(from.plusHours(2)), mapper.findActiveInPeriod(period,
                options.pageable(PageRequest.of(1, 1)).build()).stream().map(HealthInfo::getHealthInfoRegDate).toList());
        assertEquals(List.of(to, from), mapper.selectByHealthInfoRegDate(from, to, 0, 2)
                .stream().map(HealthInfo::getHealthInfoRegDate).toList());
        assertEquals(from.plusHours(2), mapper.selectByHealthInfoRegDate(from, to, 2, 2)
                .getFirst().getHealthInfoRegDate());
        assertTrue(mapper.selectByHealthInfoRegDate(from, to, 3, 2).isEmpty());
        var counts = mapper.selectDailyHealthInfoCounts(from, to);
        assertEquals(List.of(from.toLocalDate(), to.toLocalDate()),
                counts.stream().map(CompositeMonthlyRegData::date).toList());
        assertEquals(List.of(2, 1), counts.stream().map(CompositeMonthlyRegData::count).toList());
    }

    /** 空のDBからの構築で旧表が残らず、関連表と適用履歴が揃うことを確認する。 */
    @Test
    void createsDashboardUserInfoAndRelatedTables() {
        var source = factory.getConfiguration().getEnvironment().getDataSource();
        Flyway.configure().dataSource(source).load().validate();
        var tables = new JdbcTemplate(source).queryForList("""
                SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE()
                """, String.class);
        assertFalse(tables.contains("USER"));
        assertTrue(tables.containsAll(List.of("DASHBOARD_USER_INFO", "HEALTH_INFO",
                "HEALTH_INFO_FILE_SETTING", "USER_HEALTH_GOAL", "USER_RECOVERY_TOKEN",
                "USER_RECOVERY_MAIL_REQUEST", "USER_RECOVERY_THROTTLE", "ROOT_LOGIN_INFO",
                "ROOT_USER_NOTE_INFO", "ROOT_USER_ROLE_DETAIL_MT", "ROOT_USER_ROLE_MNG_MT")));
    }

    /** ユーザの採番と論理削除前後の日別集計を、同じトランザクションで確認する。 */
    @Test
    void countsUsersByRegistrationDay() {
        var mapper = session.getMapper(DashboardUserInfoMapper.class);
        assertEquals(0L, mapper.countActive(null));
        var from = LocalDateTime.of(2026, 2, 1, 0, 0);
        var to = from.plusDays(1);
        var user = new DashboardUserInfo();
        user.setPassword("fixture");
        user.setPasswordExpire(to.toLocalDate());
        user.setGenderType(0);
        user.setBirthDate(from.toLocalDate().minusYears(20));
        user.setDeleteFlag(false);
        for (var time : List.of(to, from.minusSeconds(1), from, from.plusHours(1))) {
            user.setSeqUserId(null);
            user.setRegDate(time);
            user.setUpdateDate(time);
            user.setMailAddress(time + "@example.invalid");
            assertEquals(1, mapper.insert(user));
            assertNotNull(user.getSeqUserId());
        }
        assertEquals(user.getSeqUserId(), mapper.findActiveDetail(user.getSeqUserId()).getSeqUserId());
        var counts = mapper.selectUserByRegDate(from, to);
        assertEquals(List.of(from.toLocalDate(), to.toLocalDate()),
                counts.stream().map(CompositeMonthlyRegData::date).toList());
        assertEquals(List.of(2, 1), counts.stream().map(CompositeMonthlyRegData::count).toList());
        long seqUserId = user.getSeqUserId();
        assertEquals(4L, mapper.countActive(null));
        assertEquals(0L, mapper.findCurrentVersion(seqUserId));
        var patch = new DashboardUserInfo();
        patch.setSeqUserId(seqUserId);
        patch.setMailAddress(user.getMailAddress());
        mapper.updateByPrimaryKeySelective(patch);
        assertEquals(0L, mapper.findCurrentVersion(seqUserId));
        patch.setMailAddress("changed@example.invalid");
        assertEquals(1, mapper.updateByPrimaryKeySelective(patch));
        assertEquals(1L, mapper.findCurrentVersion(seqUserId));
        user.setMailAddress(patch.getMailAddress());
        user.setPassword("replacement");
        assertEquals(1, mapper.updateByPrimaryKey(user));
        assertEquals(2L, mapper.findCurrentVersion(seqUserId));
        user.setDeleteFlag(true);
        assertEquals(1, mapper.updateByPrimaryKeySelective(user));
        assertNull(mapper.findCurrentVersion(seqUserId));
        assertNull(mapper.findActiveDetail(user.getSeqUserId()));
        assertEquals(1, mapper.selectUserByRegDate(from, to).getFirst().count());
        assertNull(mapper.findActiveById(user.getSeqUserId()));
        assertEquals(3L, mapper.countActive(null));
        assertEquals(1, mapper.deleteExpired(to));
        assertEquals(0, mapper.deleteExpired(to));
        assertEquals(3L, mapper.countActive(null));
    }

    /** 年越しの当日登録件数は作成日時と区別し、別の利用者も含め削除済みと翌日を除外する。 */
    @Test
    void countsRegistrationsByInsertTimeAcrossUsers() {
        var mapper = session.getMapper(HealthInfoMapper.class);
        var from = LocalDateTime.of(2026, 12, 31, 0, 0);
        var next = from.plusDays(1);
        assertEquals(0, mapper.countActiveRegisteredBetween(from, next));
        var backdated = measurement(1L, from);
        backdated.setHealthInfoRegDate(from.minusMonths(1));
        backdated.setDeleteFlag(false);
        assertEquals(1, mapper.insert(backdated));
        insertMeasurement(mapper, 1L, from.minusSeconds(1), false);
        insertMeasurement(mapper, 1L, from.plusHours(1), true);
        insertMeasurement(mapper, 2L, next.minusSeconds(1), false);
        insertMeasurement(mapper, 2L, next, false);
        assertEquals(2, mapper.countActiveRegisteredBetween(from, next));
        assertEquals(List.of(new CompositeMonthlyRegData(1, from.toLocalDate())),
                mapper.selectDailyHealthInfoCounts(from, next.minusSeconds(1)));
    }

    /** 日別通信はステータス未確定も含め、送信日時を基準に HTTP エラーの件数と直近の順序を検証する。 */
    @Test
    void countsRequestsAndLimitsErrorsAcrossYearBoundary() {
        var mapper = session.getMapper(ApiLogMapper.class);
        var day = LocalDateTime.of(2026, 12, 31, 0, 0);
        var month = day.withDayOfMonth(1);
        var next = day.plusDays(1);
        assertTrue(mapper.findRecentErrors(5).isEmpty());
        assertTrue(mapper.selectDailyRequestCounts(month, next).isEmpty());
        assertEquals(0, mapper.countActiveErrorsBetween(day, next));
        insertRequest("before-month", month.minusSeconds(1), 400, false);
        insertRequest("before-day", day.minusSeconds(1), 401, false);
        insertRequest("next", next, 408, false);
        insertRequest("redirect", day, 399, false);
        insertRequest("first", day, 400, false);
        insertRequest("second", day, 499, false);
        insertRequest("third", day, 500, false);
        insertRequest("last", next.minusSeconds(1), 599, false);
        insertRequest("outside", day, 600, false);
        insertRequest("pending", day, null, false);
        insertRequest("hidden", day, 500, true);
        assertEquals(4, mapper.countActiveErrorsBetween(day, next));
        assertEquals(List.of(new CompositeMonthlyRegData(1, day.minusDays(1).toLocalDate()),
                new CompositeMonthlyRegData(7, day.toLocalDate())), mapper.selectDailyRequestCounts(month, next));
        assertEquals(List.of(
                new RecentApiError("next", "GET", 408, next),
                new RecentApiError("last", "GET", 599, next.minusSeconds(1)),
                new RecentApiError("third", "GET", 500, day),
                new RecentApiError("second", "GET", 499, day),
                new RecentApiError("first", "GET", 400, day)), mapper.findRecentErrors(5));
    }

    /**
     * 未対応件数は期間を限定せず、概要の一覧は各状態から登録日時、同時刻なら管理 ID の降順で取得する。
     *
     * @throws SQLException
     *     テスト用問い合わせの登録に失敗した場合
     */
    @Test
    void countsPendingInquiriesAndLimitsRecentActiveTitles() throws SQLException {
        var mapper = session.getMapper(InquiryManagementMapper.class);
        assertTrue(mapper.findRecentActive(5).isEmpty());
        assertEquals(0, mapper.countActiveByStatuses(List.of("00")));
        try (var statement = session.getConnection().createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO INQUIRY_MANAGEMENT
                      (SEQ_INQUIRY_MNG_ID, SEQ_USER_ID, S3_KEY, TITLE, INQUIRY_STATUS, DELETE_FLAG, REG_DATE, UPDATE_DATE)
                    VALUES (1,1,'a','newest','00',FALSE,'2027-01-01','2027-01-01'),
                           (2,1,'b','old','00',FALSE,'2025-01-01','2027-01-02'),
                           (3,1,'c','pending','00',FALSE,'2026-01-01','2026-01-01'),
                           (4,1,'d','unknown','99',FALSE,'2026-01-01','2026-01-01'),
                           (5,1,'e','open','01',FALSE,'2026-01-01','2026-01-01'),
                           (6,1,'f','done','02',FALSE,'2026-01-01','2026-01-01'),
                           (7,1,'g','hidden','00',TRUE,'2027-01-02','2027-01-02')
                    """);
        }
        session.clearCache();
        assertEquals(3, mapper.countActiveByStatuses(List.of("00")));
        var time = LocalDateTime.of(2026, 1, 1, 0, 0);
        assertEquals(List.of(
                new RecentInquiry(1L, "newest", "00", "未対応", time.plusYears(1)),
                new RecentInquiry(6L, "done", "02", "完了", time),
                new RecentInquiry(5L, "open", "01", "対応中", time),
                new RecentInquiry(4L, "unknown", "99", null, time),
                new RecentInquiry(3L, "pending", "00", "未対応", time)), mapper.findRecentActive(5));
    }

    /**
     * 年末に終了した異常終了を再実行ごとに数え、一覧には未終了も含め開始日時と実行 ID の降順で返す。
     *
     * @throws SQLException
     *     実行履歴の準備に失敗した場合
     */
    @Test
    void countsFailedExecutionsAndShowsRunningJobs() throws SQLException {
        var mapper = session.getMapper(BatchJobExecutionMapper.class);
        var day = LocalDateTime.of(2026, 12, 31, 0, 0);
        var next = day.plusDays(1);
        assertEquals(0, mapper.countFailedBetween(day, next));
        assertTrue(mapper.findRecentExecutions(5).isEmpty());
        try (var statement = session.getConnection().createStatement()) {
            statement.execute("SET time_zone = '+09:00'");
            statement.executeUpdate("INSERT INTO BATCH_JOB_INSTANCE (JOB_INSTANCE_ID, JOB_NAME) VALUES (1,'a'), (2,'b')");
            statement.executeUpdate("""
                    INSERT INTO BATCH_JOB_EXECUTION
                      (JOB_EXECUTION_ID, JOB_INSTANCE_ID, CREATE_TIME, START_TIME, END_TIME, STATUS)
                    VALUES (11,1,'2026-12-30','2026-12-30','2026-12-30 23:59:59','FAILED'),
                           (12,1,'2026-12-30','2026-12-30','2026-12-31','FAILED'),
                           (13,1,'2026-12-31','2026-12-31','2026-12-31 23:59:59','FAILED'),
                           (14,2,'2026-12-31','2026-12-31','2026-12-31 12:00:00','COMPLETED'),
                           (15,2,'2026-12-31','2026-12-31','2027-01-01','FAILED'),
                           (16,1,'2026-12-31','2026-12-31 23:59:59',NULL,'STARTED'),
                           (17,2,'2026-12-31',NULL,NULL,'FAILED')
                    """);
        }
        session.clearCache();
        assertEquals(2, mapper.countFailedBetween(day, next));
        assertEquals(List.of(
                new RecentJobExecution("a", "STARTED", next.minusSeconds(1), null),
                new RecentJobExecution("b", "FAILED", day, next),
                new RecentJobExecution("b", "COMPLETED", day, day.plusHours(12)),
                new RecentJobExecution("a", "FAILED", day, next.minusSeconds(1)),
                new RecentJobExecution("a", "FAILED", day.minusDays(1), day)), mapper.findRecentExecutions(5));
    }

    /** 通信ログの期間とページ指定をMapperから直接バインドできる。 */
    @Test
    void pagesActiveApiLogsByRegistrationTime() {
        var mapper = session.getMapper(ApiLogMapper.class);
        var from = LocalDateTime.of(2026, 2, 1, 0, 0);
        var to = from.plusHours(2);
        var row = new ApiLog();
        row.setApiName("fixture");
        row.setHttpMethod("GET");
        row.setUrl("/fixture");
        for (var time : List.of(to, from, from.plusHours(1), from.minusSeconds(1))) {
            row.setTransactionId(time.toString());
            row.setRequestDate(time);
            row.setRegDate(time);
            row.setUpdateDate(time);
            row.setDeleteFlag(time.equals(from.plusHours(1)));
            assertEquals(1, mapper.insert(row));
        }
        assertEquals(from, mapper.selectByRegDate(from, to, 0, 1).getFirst().getRequestDate());
        assertEquals(to, mapper.selectByRegDate(from, to, 1, 1).getFirst().getRequestDate());
        assertTrue(mapper.selectByRegDate(from, to, 2, 1).isEmpty());
    }

    /**
     * 削除済みの問い合わせを除き、無効な種別の問い合わせも一覧に残す。
     *
     * @throws SQLException
     *     テスト用の種別マスタを更新できない場合
     */
    @Test
    void pagesActiveInquiriesWithOptionalMasterNames() throws SQLException {
        var mapper = session.getMapper(InquiryManagementMapper.class);
        assertTrue(mapper.findActiveDetails(null).isEmpty());
        insertInquiry("first", "00", false);
        insertInquiry("hidden", "00", true);
        insertInquiry("last", "01", false);
        try (var statement = session.getConnection().createStatement()) {
            assertEquals(1, statement.executeUpdate(
                    "UPDATE INQUIRY_TYPE_MT SET DELETE_FLAG = TRUE WHERE INQUIRY_TYPE = '01'"));
        }

        var options = new SelectOptionBuilder();
        assertEquals(2, mapper.findActiveDetails(options.build()).size());
        options.orderBy("IM.SEQ_INQUIRY_MNG_ID", SortType.DESC);
        options.pageable(PageRequest.of(0, 1));
        var page = mapper.findActiveDetails(options.build());
        assertEquals(1, page.size());
        assertEquals("last", page.getFirst().title());
        assertNull(page.getFirst().inquiryTypeName());
        assertEquals("未対応", page.getFirst().inquiryStatusName());
        options.pageable(PageRequest.of(1, 1));
        var next = mapper.findActiveDetails(options.build()).getFirst();
        assertEquals("first", next.title());
        assertEquals("不具合", next.inquiryTypeName());
        options.pageable(PageRequest.of(2, 1));
        assertTrue(mapper.findActiveDetails(options.build()).isEmpty());
    }

    /** 登録日時が同じ問い合わせを主キー順で一度ずつ取得し、件数にはページ指定を適用しない。 */
    @Test
    void pagesTiedInquiriesWithoutSkippingRows() {
        var mapper = session.getMapper(InquiryManagementMapper.class);
        var options = new SelectOptionBuilder();
        options.orderBy("REG_DATE", SortType.ASC);
        options.pageable(PageRequest.of(0, 2));
        assertTrue(mapper.findActiveDetails(options.build()).isEmpty());
        for (String title : List.of("one", "two", "hidden", "three", "four", "five")) {
            insertInquiry(title, "00", title.equals("hidden"));
        }
        var expected = List.of(List.of("one", "two"), List.of("three", "four"), List.of("five"), List.of());
        for (int page = 0; page < expected.size(); page++) {
            options.pageable(PageRequest.of(page, 2));
            assertEquals(expected.get(page), mapper.findActiveDetails(options.build()).stream().map(CompositeInquiry::title).toList());
        }
        assertEquals(5L, mapper.countActive(null));
        assertEquals(5L, mapper.countActiveByStatuses(List.of("00")));
        assertEquals(5L, mapper.countActiveByStatuses(List.of("01", "00")));
        assertEquals(0L, mapper.countActiveByStatuses(List.of("01", "02")));
        assertEquals(0L, mapper.countActiveByStatuses(List.of()));
        assertEquals(0L, mapper.countActiveByStatuses(null));
    }

    /**
     * 実行履歴を先に区切り、同じ実行の引数をページ境界で分割しない。
     *
     * @throws SQLException
     *     実行履歴の準備に失敗した場合
     */
    @Test
    void pagesExecutionsBeforeJoiningParameters() throws SQLException {
        var mapper = session.getMapper(BatchJobExecutionMapper.class);
        assertEquals(0L, mapper.count());
        assertTrue(mapper.selectPageable(PageRequest.of(0, 1)).isEmpty());
        try (var statement = session.getConnection().createStatement()) {
            statement.executeUpdate("INSERT INTO BATCH_JOB_INSTANCE (JOB_INSTANCE_ID, JOB_NAME) VALUES (1,'a'), (2,'b')");
            statement.executeUpdate("""
                    INSERT INTO BATCH_JOB_EXECUTION
                      (JOB_EXECUTION_ID, JOB_INSTANCE_ID, CREATE_TIME, START_TIME, END_TIME, STATUS)
                    VALUES (11,1,'2026-02-01','2026-02-01','2026-02-01','FAILED'),
                           (12,1,'2026-02-01','2026-02-01','2026-02-01','COMPLETED'),
                           (13,2,'2026-02-01','2026-02-01','2026-02-01','STOPPED')
                    """);
            statement.executeUpdate("""
                    INSERT INTO BATCH_JOB_EXECUTION_PARAMS
                      (JOB_EXECUTION_ID, PARAMETER_NAME, PARAMETER_TYPE, PARAMETER_VALUE, IDENTIFYING)
                    VALUES (11,'run.id','Long','1','Y'), (12,'day','String','01','Y'), (12,'area','String','A','Y')
                    """);
        }
        // JDBCによる準備はMyBatisのセッションキャッシュを無効化しない。
        session.clearCache();
        assertEquals(3L, mapper.count());
        var first = mapper.selectPageable(PageRequest.of(0, 1));
        assertEquals(1, first.size());
        assertNull(first.getFirst().parameterName());
        assertEquals("FAILED", first.getFirst().status());
        var middle = mapper.selectPageable(PageRequest.of(1, 1));
        assertEquals(List.of("area", "day"), middle.stream().map(CustomJobData::parameterName).toList());
        assertEquals(List.of("STOPPED"), mapper.selectPageable(PageRequest.of(2, 1)).stream()
                .map(CustomJobData::status).toList());
        assertTrue(mapper.selectPageable(PageRequest.of(3, 1)).isEmpty());

        var from = LocalDateTime.of(2026, 1, 30, 0, 0);
        var expected = List.of("FAILED", "COMPLETED", "STOPPED");
        for (int page = 0; page < expected.size(); page++) {
            List<CustomJobData> rows = session.selectList(BatchJobExecutionMapper.class.getName() + ".selectByCreateTime",
                    Map.of("from", from, "to", from.plusDays(5), "_page", page, "_skiprows", page, "_pagesize", 1));
            assertEquals(List.of(expected.get(page)), rows.stream().map(CustomJobData::status).toList());
            assertNull(rows.getFirst().parameterName());
            assertNull(rows.getFirst().parameterValue());
        }
    }

    /**
     * 管理者の結合結果で同じ型のID、権限名、権限コード、日時が正しい引数に対応することを確認する。
     *
     * @throws SQLException
     *     テスト行を登録できない場合
     */
    @Test
    void mapsAdministratorAndRoleColumnsToRecordComponents() throws SQLException {
        try (var statement = session.getConnection().createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO ROOT_USER_ROLE_MNG_MT (SEQ_ROOT_USER_ROLE_MNG_MT_ID, REG_DATE, UPDATE_DATE)
                    VALUES (81002, NOW(), NOW())
                    """);
            statement.executeUpdate("""
                    INSERT INTO ROOT_ROLE_MT (SEQ_ROOT_ROLE_MT_ID, ROLE, ROLE_NAME, REG_DATE, UPDATE_DATE)
                    VALUES (81004, '98', 'fixture', NOW(), NOW())
                    """);
            statement.executeUpdate("""
                    INSERT INTO ROOT_USER_ROLE_DETAIL_MT
                        (SEQ_ROOT_USER_ROLE_DETAIL_MT_ID, SEQ_ROOT_USER_ROLE_MNG_MT_ID,
                         SEQ_ROOT_ROLE_MT_ID, REG_DATE, UPDATE_DATE)
                    VALUES (81003, 81002, 81004, NOW(), NOW())
                    """);
            statement.executeUpdate("""
                    INSERT INTO ROOT_LOGIN_INFO
                        (SEQ_ROOT_LOGIN_INFO_ID, SEQ_ROOT_USER_ROLE_MNG_MT_ID, PASSWORD,
                         PASSWORD_EXPIRE, REG_DATE, UPDATE_DATE)
                    VALUES (81001, 81002, 'fixture', '2030-01-01', '2026-02-01', '2026-02-02')
                    """);
        }
        var rows = session.getMapper(RootLoginInfoMapper.class).findActiveWithRoles(81001L);
        assertEquals(1, rows.size());
        var user = rows.getFirst();
        assertEquals(81001L, user.seqRootLoginInfoId());
        assertEquals(81002L, user.seqRootUserRoleMngMtId());
        assertEquals(81003L, user.seqRootUserRoleDetailMtId());
        assertFalse(user.deleteFlag());
        assertNull(user.remarks());
        assertEquals("98", user.role());
        assertEquals("fixture", user.roleName());
        assertEquals(LocalDateTime.of(2026, 2, 1, 0, 0), user.regDate());
        assertEquals(user.regDate().plusDays(1), user.updateDate());
        assertEquals(2030, user.passwordExpire().getYear());
    }

    /** 送信の二重開始と期限を超える再試行を拒否し、再取得時に試行回数を引き継ぐ。 */
    @Test
    void retriesOnlySendingRequestsWithinLifetime() {
        var mapper = session.getMapper(UserRecoveryMailRequestMapper.class);
        mapper.enqueue("expired", 0);
        mapper.enqueue("fixture", 600);
        var request = mapper.lockNextRequest();
        assertEquals("fixture", request.encryptedAddress());
        assertEquals(0, request.attempts());
        long id = request.requestId();
        assertEquals(0, mapper.retry(id, 0));
        assertEquals(1, mapper.markSending(id));
        assertEquals(0, mapper.markSending(id));
        assertNull(mapper.lockNextRequest());
        assertEquals(0, mapper.retry(id, 601));
        assertEquals(1, mapper.retry(id, 0));
        assertEquals(1, mapper.lockNextRequest().attempts());
        mapper.deleteRequest(id);
        assertNull(mapper.lockNextRequest());
    }

    /** NOT NULL違反後のロールバックで先行する正常な登録も取り消される。 */
    @Test
    void rollsBackAfterConstraintViolation() {
        var mapper = session.getMapper(UserRecoveryMailRequestMapper.class);
        mapper.enqueue("fixture", 600);
        assertNotNull(mapper.lockNextRequest());
        var failure = assertThrows(PersistenceException.class,
                () -> mapper.enqueue(null, 600));
        assertEquals(1048,
                assertInstanceOf(SQLException.class, failure.getCause()).getErrorCode());
        session.rollback();
        assertNull(mapper.lockNextRequest());
        try (var other = factory.openSession()) {
            assertNull(other.getMapper(UserRecoveryMailRequestMapper.class).lockNextRequest());
        }
    }

    /**
     * 同一トランザクションで権限管理とログイン情報を2組登録し、採番値で登録内容を照合する。
     *
     * @param marker
     *     接続を区別する文字列
     * @param barrier
     *     ログイン情報の登録直前に両接続を同期するバリア
     * @return 採番された管理者サイトユーザログイン情報ID
     * @throws Exception
     *     同期または登録に失敗した場合
     */
    private List<Long> insertAdministrators(String marker, CyclicBarrier barrier) throws Exception {
        ArrayList<Long> ids = new ArrayList<>();
        var time = LocalDateTime.of(2026, 2, 1, 0, 0);
        try (var sql = factory.openSession(false)) {
            var roles = sql.getMapper(RootUserRoleMngMtMapper.class);
            var logins = sql.getMapper(RootLoginInfoMapper.class);
            try {
                for (int i = 0; i < 2; i++) {
                    var role = new RootUserRoleMngMt();
                    role.setRegDate(time);
                    role.setUpdateDate(time);
                    assertEquals(1, roles.insert(role));
                    assertNotNull(role.getSeqRootUserRoleMngMtId());

                    var login = new RootLoginInfo();
                    login.setSeqRootUserRoleMngMtId(role.getSeqRootUserRoleMngMtId());
                    login.setPassword("fixture");
                    login.setPasswordExpire(time.toLocalDate().plusMonths(1));
                    login.setRemarks(marker + i);
                    login.setDeleteFlag(false);
                    login.setRegDate(time);
                    login.setUpdateDate(time);
                    barrier.await(10, TimeUnit.SECONDS);
                    assertEquals(1, logins.insert(login));
                    var id = login.getSeqRootLoginInfoId();
                    assertNotNull(id);
                    var saved = logins.findActiveById(id);
                    assertNotNull(saved);
                    assertEquals(marker + i, saved.getRemarks());
                    assertEquals(role.getSeqRootUserRoleMngMtId(), saved.getSeqRootUserRoleMngMtId());
                    ids.add(id);
                }
            } finally {
                sql.rollback();
            }
        }
        return ids;
    }

    /**
     * 検索境界の検証用に健康情報を登録する。
     *
     * @param mapper
     *     登録用Mapper
     * @param seqUserId
     *     ユーザID
     * @param time
     *     健康情報作成日時
     * @param deleted
     *     論理削除の有無
     * @return 採番された健康情報ID
     */
    private Long insertMeasurement(HealthInfoMapper mapper, long seqUserId, LocalDateTime time, boolean deleted) {
        var row = measurement(seqUserId, time);
        row.setHealthInfoRegDate(time);
        row.setDeleteFlag(deleted);
        assertEquals(1, mapper.insert(row));
        assertNotNull(row.getSeqHealthInfoId());
        return row.getSeqHealthInfoId();
    }

    /**
     * テスト用の健康情報に共通項目を設定する。
     *
     * @param seqUserId
     *     ユーザID
     * @param time
     *     登録・更新日時
     * @return 採番前の健康情報
     */
    private HealthInfo measurement(long seqUserId, LocalDateTime time) {
        var row = new HealthInfo();
        row.setSeqUserId(seqUserId);
        row.setHeight(BigDecimal.valueOf(170));
        row.setWeight(BigDecimal.valueOf(60));
        row.setBmi(BigDecimal.valueOf(21));
        row.setStandardWeight(BigDecimal.valueOf(64));
        row.setSeqBmiRangeMtId(1L);
        row.setRegDate(time);
        row.setUpdateDate(time);
        return row;
    }

    /**
     * 送信日時と登録日時を取り違えた場合に集計が変わるテスト用の通信を登録する。
     *
     * @param name
     *     API 名
     * @param sent
     *     要求送信日時
     * @param status
     *     HTTP ステータス。未確定なら null
     * @param deleted
     *     論理削除の有無
     */
    private void insertRequest(String name, LocalDateTime sent, Integer status, boolean deleted) {
        var row = new ApiLog();
        row.setApiName(name);
        row.setTransactionId(name);
        row.setHttpMethod("GET");
        row.setUrl("/fixture");
        row.setRequestDate(sent);
        row.setHttpStatus(status);
        row.setRegDate(sent.plusDays(2));
        row.setUpdateDate(row.getRegDate());
        row.setDeleteFlag(deleted);
        assertEquals(1, session.getMapper(ApiLogMapper.class).insert(row));
    }

    /**
     * 並び順と結合先を識別できる問い合わせを登録する。
     *
     * @param title
     *     一覧で識別するタイトル
     * @param type
     *     種別コード
     * @param deleted
     *     論理削除の有無
     */
    private void insertInquiry(String title, String type, boolean deleted) {
        var row = new InquiryManagement();
        row.setSeqUserId(1L);
        row.setTitle(title);
        row.setS3Key("test/" + title);
        row.setInquiryType(type);
        row.setInquiryStatus("00");
        row.setDeleteFlag(deleted);
        row.setRegDate(LocalDateTime.of(2026, 1, 1, 0, 0));
        row.setUpdateDate(row.getRegDate());
        assertEquals(1, session.getMapper(InquiryManagementMapper.class).insert(row));
    }
}
