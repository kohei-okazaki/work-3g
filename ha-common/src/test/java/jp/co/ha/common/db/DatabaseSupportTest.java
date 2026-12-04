package jp.co.ha.common.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.db.annotation.Crypt;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.util.Builder;

/**
 * DB検索パラメーター、キャッシュ、JDBC設定、暗号化対象フィールドの契約を検証する。
 *
 * @version 1.0.0
 */
public class DatabaseSupportTest {

    /** 複数の並び順とページの位置がMyBatis用の検索条件に引き継がれることを確認する。 */
    @Test
    void buildsOrderingAndPagination() {
        Builder<SelectOption> builder = new SelectOptionBuilder().orderBy("date", SortType.DESC)
                .orderBy("seq", SortType.ASC).limit(40).pageable(PageRequest.of(2, 15));
        SelectOption option = builder.build();

        assertEquals("date DESC,seq ASC", option.getOrderBy());
        assertEquals(40, option.getLimit());
        assertEquals(30, option.toRowBounds().getOffset());
        assertEquals(15, option.toRowBounds().getLimit());
        assertEquals(10000, new SelectOptionBuilder().build().getLimit());
    }

    /** 初回だけ読み込み、削除後は次の取得時に新しい値を読み込むことを確認する。 */
    @Test
    void preservesAndInvalidatesCachedResults() {
        TestCache cache = new TestCache();
        AtomicInteger loads = new AtomicInteger();

        List<Integer> initial = cache.get(() -> List.of(loads.incrementAndGet()));
        assertEquals(List.of(1), initial);
        assertSame(initial, cache.get(() -> List.of(loads.incrementAndGet())));
        cache.delete();
        assertEquals(List.of(2), cache.get(() -> List.of(loads.incrementAndGet())));
        assertEquals(2, loads.get());
    }

    /**
     * JDBC設定を束縛し、DAOがクエリーの行とSQL例外を処理することを確認する。
     *
     * @throws BaseException
     *     テスト用JDBC処理に失敗した場合
     */
    @Test
    void bindsJdbcSettingsAndExecutesInMemoryQueries() throws BaseException {
        Binder binder = new Binder(new MapConfigurationPropertySource(java.util.Map.of(
                "jdbc.driver-class-name", "org.h2.Driver", "jdbc.url", "jdbc:h2:mem:common-dao",
                "jdbc.username", "sa", "jdbc.password", "")));
        JdbcProperties settings = binder.bind("jdbc", Bindable.of(JdbcProperties.class)).get();

        var original = (org.springframework.context.ApplicationContext)
                ReflectionTestUtils.getField(jp.co.ha.common.system.BeanLoader.class, "context");
        try (var context = new org.springframework.context.support.StaticApplicationContext()) {
            context.getBeanFactory().registerSingleton("jdbcProperties", settings);
            context.refresh();
            jp.co.ha.common.system.BeanLoader.setContext(context);

            BaseDao dao = new TestDao();
            dao.connect();
            try {
                assertEquals(0, dao.execute("SELECT 1", BaseDao.SqlType.SELECT));
                assertTrue(dao.hasNext());
                assertFalse(dao.hasNext());
                BaseException error = assertThrows(BaseException.class,
                        () -> dao.execute("SELECT * FROM nonexistent_table", BaseDao.SqlType.SELECT));
                assertEquals(CommonErrorCode.DB_SQL_EXE_ERROR, error.getErrorCode());
            } finally {
                dao.close();
            }
        } finally {
            jp.co.ha.common.system.BeanLoader.setContext(original);
        }
    }

    /** 暗号化対象の項目だけを変換し、未設定値と公開項目を保持することを確認する。 */
    @Test
    void transformsOnlyAnnotatedEntityValues() {
        Crypter crypter = mock(Crypter.class);
        when(crypter.encrypt("original")).thenReturn("encrypted");
        when(crypter.decrypt("encrypted")).thenReturn("original");
        EntityCrypter entityCrypter = new EntityCrypterImpl();
        ReflectionTestUtils.setField(entityCrypter, "crypter", crypter);
        ExampleEntity entity = new ExampleEntity();

        entityCrypter.encrypt(entity);
        assertEquals("encrypted", entity.getSensitive());
        assertEquals("visible", entity.getPublicName());
        assertNull(entity.getMissing());

        entityCrypter.decrypt(entity);
        assertEquals("original", entity.getSensitive());
        org.mockito.Mockito.verify(crypter).encrypt("original");
        org.mockito.Mockito.verify(crypter).decrypt("encrypted");
        verifyNoMoreInteractions(crypter);
    }

    /**
     * 長い保持期間を使い、キャッシュの期限が時差の影響を受けない検証用実装。
     *
     * @version 1.0.0
     */
    public static class TestCache extends BaseOnmemoryCache<Integer> {
        @Override
        protected long getExpireSeconds() {
            return java.time.Duration.ofDays(7).toMillis();
        }

        @Override
        protected String getTableName() {
            return "TEST";
        }
    }

    /**
     * テスト用のインメモリーDBへアクセスする最小限のDAO。
     *
     * @version 1.0.0
     */
    public static class TestDao extends BaseDao {
    }

    /**
     * 暗号化対象と平文の項目を併せ持つ検証用エンティティー。
     *
     * @version 1.0.0
     */
    public static class ExampleEntity {
        /** 暗号化と復号の対象。 */
        @Crypt
        private String sensitive = "original";
        /** 値がない場合の暗号化対象。 */
        @Crypt
        private String missing;
        /** 変換を受けない公開名。 */
        private String publicName = "visible";

        /**
         * 暗号化によって変換される項目を取得する。
         *
         * @return 保存対象の機密項目
         */
        public String getSensitive() {
            return sensitive;
        }

        /**
         * 暗号化のテスト対象となる項目の値を設定する。
         *
         * @param sensitive
         *     暗号化処理で更新する機密項目
         */
        public void setSensitive(String sensitive) {
            this.sensitive = sensitive;
        }

        /**
         * 暗号化の対象から除外される未設定値を取得する。
         *
         * @return 値が未設定の機密項目
         */
        public String getMissing() {
            return missing;
        }

        /**
         * 未設定値の扱いを確認するための項目を設定する。
         *
         * @param missing
         *     暗号化対象への設定値
         */
        public void setMissing(String missing) {
            this.missing = missing;
        }

        /**
         * 暗号化の対象外で保持される名前を取得する。
         *
         * @return 暗号化の影響を受けない公開名
         */
        public String getPublicName() {
            return publicName;
        }
    }
}
