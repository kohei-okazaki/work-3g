package jp.co.ha.db.mapper.custom;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.SQLException;
import java.time.LocalDateTime;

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

import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.InquiryManagementExample;
import jp.co.ha.db.entity.InquiryTypeMt;
import jp.co.ha.db.mapper.InquiryManagementMapper;
import jp.co.ha.db.mapper.InquiryTypeMtMapper;

/**
 * Flywayで構築した専用MySQLで問い合わせ一覧と回復メールのSQLを検証する。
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
        configuration.addMapper(InquiryManagementMapper.class);
        configuration.addMapper(InquiryTypeMtMapper.class);
        configuration.addMapper(CompositeInquriyMapper.class);
        configuration.addMapper(RecoveryMailMapper.class);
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

    /** 削除済みの問い合わせを除き、無効な種別の問い合わせも一覧に残す。 */
    @Test
    void pagesActiveInquiriesWithOptionalMasterNames() {
        var mapper = session.getMapper(CompositeInquriyMapper.class);
        assertTrue(mapper.selectAll(null).isEmpty());
        insertInquiry("first", "00", false);
        insertInquiry("hidden", "00", true);
        insertInquiry("last", "01", false);
        var type = new InquiryTypeMt();
        type.setInquiryType("01");
        type.setDeleteFlag(true);
        assertEquals(1, session.getMapper(InquiryTypeMtMapper.class)
                .updateByPrimaryKeySelective(type));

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
        assertEquals(1,
                session.getMapper(InquiryManagementMapper.class).insertSelective(row));
    }
}
