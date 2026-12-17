package jp.co.ha.db.mapper.custom;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoExample;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.InquiryManagementExample;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.NewsInfoExample;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.UserExample;
import jp.co.ha.db.entity.custom.CompositeHealthInfoKey;
import jp.co.ha.db.entity.custom.CompositeInquiry;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;
import jp.co.ha.db.entity.custom.CustomJobData;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.InquiryManagementMapper;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootUserRoleDetailMtMapper;
import jp.co.ha.db.mapper.UserMapper;

/**
 * Flywayで構築した専用MySQLで明細、集計、問い合わせ一覧と回復メールのSQLを検証する。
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
        mysql = new MySQLContainer("mysql:9.7.4");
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
        configuration.addMapper(CompositeUserMapper.class);
        configuration.addMapper(CompositeHealthInfoMapper.class);
        configuration.addMapper(NewsInfoMapper.class);
        configuration.addMapper(RootUserRoleDetailMtMapper.class);
        configuration.addMapper(UserMapper.class);
        configuration.addMapper(InquiryManagementMapper.class);
        configuration.addMapper(DataPurgeMapper.class);
        configuration.addMapper(CompositeInquriyMapper.class);
        configuration.addMapper(RecoveryMailMapper.class);
        configuration.addMapper(CustomJobMapper.class);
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

    /** 失敗時もテストデータとマスタ変更を取り消す。 */
    @AfterEach
    void rollback() {
        try (var current = session) {
            current.rollback();
        }
    }

    /** 旧SQL IDに空条件を渡しても書き込めず、主キーを指定した部分更新だけが反映される。 */
    @Test
    void limitsNewsWritesToOnePrimaryKey() {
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
        }

        var patch = new NewsInfo();
        patch.setDeleteFlag(true);
        var emptyGroup = new NewsInfoExample();
        emptyGroup.createCriteria();
        var emptyList = new NewsInfoExample();
        emptyList.createCriteria().andSeqNewsInfoIdIn(List.of());
        String namespace = NewsInfoMapper.class.getName() + ".";
        for (var example : new NewsInfoExample[] { null, new NewsInfoExample(), emptyGroup, emptyList }) {
            assertThrows(PersistenceException.class, () -> session.delete(namespace + "deleteByExample", example));
            var params = new HashMap<String, Object>();
            params.put("row", patch);
            params.put("example", example);
            assertThrows(PersistenceException.class,
                    () -> session.update(namespace + "updateByExampleSelective", params));
        }
        assertEquals(0, mapper.updateByPrimaryKeySelective(patch));
        assertEquals(0, mapper.deleteByPrimaryKey(null));
        patch.setSeqNewsInfoId(91001L);
        var target = new NewsInfoExample();
        target.createCriteria().andSeqNewsInfoIdEqualTo(91001L);
        assertFalse(mapper.selectByExample(target).getFirst().getDeleteFlag());
        assertEquals(1, mapper.updateByPrimaryKeySelective(patch));
        assertTrue(mapper.selectByExample(target).getFirst().getDeleteFlag());
        assertEquals("test-91001", mapper.selectByExample(target).getFirst().getS3Key());
        var other = new NewsInfo();
        other.setSeqNewsInfoId(91002L);
        mapper.updateByPrimaryKeySelective(other);
        var unaffected = new NewsInfoExample();
        unaffected.createCriteria().andSeqNewsInfoIdEqualTo(91002L);
        assertFalse(mapper.selectByExample(unaffected).getFirst().getDeleteFlag());
        assertEquals("test-91002", mapper.selectByExample(unaffected).getFirst().getS3Key());
        assertEquals(1, mapper.deleteByPrimaryKey(91001L));
        assertTrue(mapper.selectByExample(target).isEmpty());
        assertEquals(1, mapper.selectByExample(unaffected).size());
    }

    /** ファイル設定の主キー検索と全列更新が指定したユーザだけに適用される。 */
    @Test
    void findsAndUpdatesSettingsByUserId() {
        var mapper = session.getMapper(HealthInfoFileSettingMapper.class);
        var row = new HealthInfoFileSetting();
        row.setHeaderFlag(false);
        row.setFooterFlag(false);
        row.setMaskFlag(false);
        row.setEnclosureCharFlag(false);
        row.setRegDate(LocalDateTime.of(2026, 2, 1, 0, 0));
        row.setUpdateDate(row.getRegDate());
        for (long id : List.of(91001L, 91002L)) {
            row.setSeqUserId(id);
            assertEquals(1, mapper.insert(row));
        }
        var setting = mapper.selectByPrimaryKey(91001L);
        assertEquals(91001L, setting.getSeqUserId());
        setting.setHeaderFlag(true);
        assertEquals(1, mapper.updateByPrimaryKey(setting));
        assertTrue(mapper.selectByPrimaryKey(91001L).getHeaderFlag());
        assertFalse(mapper.selectByPrimaryKey(91002L).getHeaderFlag());
        assertNull(mapper.selectByPrimaryKey(null));
    }

    /**
     * 同じ管理IDの権限明細はまとめて削除し、別の管理IDの明細を残す。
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

    /** 健康情報の明細はID順、日別件数は日付順で、両方とも削除行と範囲外を除く。 */
    @Test
    void pagesHealthInfoAndCountsActiveRegistrations() {
        var mapper = session.getMapper(HealthInfoMapper.class);
        var from = LocalDateTime.of(2026, 2, 1, 0, 0);
        var to = from.plusDays(2).minusSeconds(1);
        var row = new HealthInfo();
        row.setSeqUserId(1L);
        row.setHeight(BigDecimal.valueOf(170));
        row.setWeight(BigDecimal.valueOf(60));
        row.setBmi(BigDecimal.valueOf(21));
        row.setStandardWeight(BigDecimal.valueOf(64));
        row.setSeqBmiRangeMtId(1L);
        row.setRegDate(from);
        row.setUpdateDate(from);
        for (var time : List.of(to, from.plusHours(1), from, from.plusHours(2), to.plusSeconds(1))) {
            row.setSeqHealthInfoId(null);
            row.setHealthInfoRegDate(time);
            row.setDeleteFlag(time.equals(from.plusHours(1)));
            assertEquals(1, mapper.insert(row));
            assertNotNull(row.getSeqHealthInfoId());
            var inserted = new HealthInfoExample();
            inserted.createCriteria().andSeqHealthInfoIdEqualTo(row.getSeqHealthInfoId());
            assertEquals(time, mapper.selectByExample(inserted).getFirst().getHealthInfoRegDate());
        }
        var details = session.getMapper(CompositeHealthInfoMapper.class);
        var key = new CompositeHealthInfoKey();
        key.setSeqHealthInfoId(row.getSeqHealthInfoId());
        key.setSeqUserId(row.getSeqUserId());
        assertEquals(row.getSeqHealthInfoId(), details.selectByPrimaryKey(key).getSeqHealthInfoId());
        key.setSeqUserId(2L);
        assertNull(details.selectByPrimaryKey(key));
        var example = new HealthInfoExample();
        example.createCriteria().andSeqUserIdEqualTo(1L).andDeleteFlagEqualTo(false);
        example.setOrderByClause("HEALTH_INFO_REG_DATE ASC,SEQ_HEALTH_INFO_ID DESC");
        example.setLimit(0);
        assertTrue(mapper.selectByExample(example).isEmpty());
        example.setLimit(2);
        assertEquals(List.of(from, from.plusHours(2)), mapper.selectByExample(example)
                .stream().map(HealthInfo::getHealthInfoRegDate).toList());
        example.setPageable(PageRequest.of(1, 1));
        assertEquals(List.of(from.plusHours(2)), mapper.selectByExample(example)
                .stream().map(HealthInfo::getHealthInfoRegDate).toList());
        assertEquals(List.of(to, from), mapper.selectByHealthInfoRegDate(from, to, 0, 2)
                .stream().map(HealthInfo::getHealthInfoRegDate).toList());
        assertEquals(from.plusHours(2), mapper.selectByHealthInfoRegDate(from, to, 2, 2)
                .getFirst().getHealthInfoRegDate());
        assertTrue(mapper.selectByHealthInfoRegDate(from, to, 3, 2).isEmpty());
        var counts = mapper.selectDailyHealthInfoCounts(from, to);
        assertEquals(List.of(from.toLocalDate(), to.toLocalDate()),
                counts.stream().map(CompositeMonthlyRegData::getDate).toList());
        assertEquals(List.of(2, 1), counts.stream().map(CompositeMonthlyRegData::getCount).toList());
    }

    /** ユーザの採番と論理削除前後の日別集計を、同じトランザクションで確認する。 */
    @Test
    void countsUsersByRegistrationDay() {
        var mapper = session.getMapper(UserMapper.class);
        var from = LocalDateTime.of(2026, 2, 1, 0, 0);
        var to = from.plusDays(1);
        var user = new User();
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
            user.setApiKey("fixture-" + time);
            assertEquals(1, mapper.insert(user));
            assertNotNull(user.getSeqUserId());
        }
        var users = session.getMapper(CompositeUserMapper.class);
        assertEquals(user.getSeqUserId(), users.selectByPrimaryKey(user.getSeqUserId()).getSeqUserId());
        var counts = mapper.selectUserByRegDate(from, to);
        assertEquals(List.of(from.toLocalDate(), to.toLocalDate()),
                counts.stream().map(CompositeMonthlyRegData::getDate).toList());
        assertEquals(List.of(2, 1), counts.stream().map(CompositeMonthlyRegData::getCount).toList());
        user.setDeleteFlag(true);
        assertEquals(1, mapper.updateByPrimaryKeySelective(user));
        assertNull(users.selectByPrimaryKey(user.getSeqUserId()));
        assertEquals(1, mapper.selectUserByRegDate(from, to).getFirst().getCount());
        var target = new UserExample();
        target.createCriteria().andSeqUserIdEqualTo(user.getSeqUserId());
        assertTrue(mapper.selectByExample(target).getFirst().getDeleteFlag());
        assertEquals(1, session.getMapper(DataPurgeMapper.class).deleteExpired("user", to));
        assertTrue(mapper.selectByExample(target).isEmpty());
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
        var mapper = session.getMapper(CompositeInquriyMapper.class);
        assertTrue(mapper.selectAll(null).isEmpty());
        insertInquiry("first", "00", false);
        insertInquiry("hidden", "00", true);
        insertInquiry("last", "01", false);
        try (var statement = session.getConnection().createStatement()) {
            assertEquals(1, statement.executeUpdate(
                    "UPDATE INQUIRY_TYPE_MT SET DELETE_FLAG = TRUE WHERE INQUIRY_TYPE = '01'"));
        }

        var example = new InquiryManagementExample();
        assertEquals(2, mapper.selectAll(example).size());
        example.setOrderByClause("IM.SEQ_INQUIRY_MNG_ID DESC");
        example.setPageable(PageRequest.of(0, 1));
        var page = mapper.selectAll(example);
        assertEquals(1, page.size());
        assertEquals("last", page.getFirst().getTitle());
        assertNull(page.getFirst().getInquiryTypeName());
        assertEquals("未対応", page.getFirst().getInquiryStatusName());
        example.setPageable(PageRequest.of(1, 1));
        var next = mapper.selectAll(example).getFirst();
        assertEquals("first", next.getTitle());
        assertEquals("不具合", next.getInquiryTypeName());
        example.setPageable(PageRequest.of(2, 1));
        assertTrue(mapper.selectAll(example).isEmpty());
    }

    /** 登録日時が同じ問い合わせを主キー順で一度ずつ取得し、件数にはページ指定を適用しない。 */
    @Test
    void pagesTiedInquiriesWithoutSkippingRows() {
        var mapper = session.getMapper(CompositeInquriyMapper.class);
        var example = new InquiryManagementExample();
        example.setOrderByClause("REG_DATE ASC");
        example.setPageable(PageRequest.of(0, 2));
        assertTrue(mapper.selectAll(example).isEmpty());
        for (String title : List.of("one", "two", "hidden", "three", "four", "five")) {
            insertInquiry(title, "00", title.equals("hidden"));
        }
        var expected = List.of(List.of("one", "two"), List.of("three", "four"), List.of("five"), List.of());
        for (int page = 0; page < expected.size(); page++) {
            example.setPageable(PageRequest.of(page, 2));
            assertEquals(expected.get(page), mapper.selectAll(example).stream().map(CompositeInquiry::getTitle).toList());
        }
        example.createCriteria().andDeleteFlagEqualTo(false);
        assertEquals(5L, session.getMapper(InquiryManagementMapper.class).countByExample(example));
    }

    /**
     * 実行履歴を先に区切り、同じ実行の引数をページ境界で分割しない。
     *
     * @throws SQLException
     *     実行履歴の準備に失敗した場合
     */
    @Test
    void pagesExecutionsBeforeJoiningParameters() throws SQLException {
        var mapper = session.getMapper(CustomJobMapper.class);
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
        assertNull(first.getFirst().getParameterName());
        assertEquals("FAILED", first.getFirst().getStatus());
        var middle = mapper.selectPageable(PageRequest.of(1, 1));
        assertEquals(List.of("area", "day"), middle.stream().map(CustomJobData::getParameterName).toList());
        assertEquals(List.of("STOPPED"), mapper.selectPageable(PageRequest.of(2, 1)).stream()
                .map(CustomJobData::getStatus).toList());
        assertTrue(mapper.selectPageable(PageRequest.of(3, 1)).isEmpty());

        var from = LocalDateTime.of(2026, 1, 30, 0, 0);
        var expected = List.of("FAILED", "COMPLETED", "STOPPED");
        for (int page = 0; page < expected.size(); page++) {
            List<CustomJobData> rows = session.selectList(CustomJobMapper.class.getName() + ".selectByCreateTime",
                    Map.of("from", from, "to", from.plusDays(5), "_page", page, "_skiprows", page, "_pagesize", 1));
            assertEquals(List.of(expected.get(page)), rows.stream().map(CustomJobData::getStatus).toList());
        }
    }

    /** 送信の二重開始と期限を超える再試行を拒否し、再取得時に試行回数を引き継ぐ。 */
    @Test
    void retriesOnlySendingRequestsWithinLifetime() {
        var mapper = session.getMapper(RecoveryMailMapper.class);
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
        var mapper = session.getMapper(RecoveryMailMapper.class);
        mapper.enqueue("fixture", 600);
        assertNotNull(mapper.lockNextRequest());
        var failure = assertThrows(PersistenceException.class,
                () -> mapper.enqueue(null, 600));
        assertEquals(1048,
                assertInstanceOf(SQLException.class, failure.getCause()).getErrorCode());
        session.rollback();
        assertNull(mapper.lockNextRequest());
        try (var other = factory.openSession()) {
            assertNull(other.getMapper(RecoveryMailMapper.class).lockNextRequest());
        }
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
