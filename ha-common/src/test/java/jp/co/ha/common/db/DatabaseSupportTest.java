package jp.co.ha.common.db;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.db.annotation.Crypt;
import jp.co.ha.common.util.Builder;

/**
 * DB検索パラメーターと暗号化対象フィールドの契約を検証する。
 *
 * @version 1.0.0
 */
public class DatabaseSupportTest {

    /** 複数の並び順とページの位置がMyBatis用の検索条件に引き継がれることを確認する。 */
    @Test
    void buildsOrderingAndPagination() {
        Builder<SelectOption> builder = new SelectOptionBuilder()
                .orderBy("date", SortType.DESC)
                .orderBy("seq", SortType.ASC).limit(40).pageable(PageRequest.of(2, 15));
        SelectOption option = builder.build();

        assertEquals("date DESC,seq ASC", option.getOrderBy());
        assertEquals(40, option.getLimit());
        assertEquals(30, option.getPageable().getOffset());
        assertEquals(15, option.getPageable().getPageSize());
        assertEquals(10000, new SelectOptionBuilder().build().getLimit());
    }

    /** 大きい開始位置を保持し、無効なページ条件での検索を拒否する。 */
    @Test
    void validatesPageRangeWithoutNarrowingOffset() {
        var option = new SelectOptionBuilder().pageable(PageRequest.of(Integer.MAX_VALUE, 2)).build();
        assertEquals(4294967294L, option.getPageable().getOffset());
        assertThrows(IllegalArgumentException.class, () -> new SelectOptionBuilder().limit(-1).build());
        assertThrows(IllegalArgumentException.class, () -> new SelectOptionBuilder().pageable(Pageable.unpaged()).build());
        var invalid = mock(Pageable.class);
        when(invalid.getPageSize()).thenReturn(0);
        assertThrows(IllegalArgumentException.class, () -> new SelectOptionBuilder().pageable(invalid).build());
        when(invalid.getPageSize()).thenReturn(10);
        when(invalid.getOffset()).thenReturn(-1L);
        assertThrows(IllegalArgumentException.class, () -> new SelectOptionBuilder().pageable(invalid).build());
    }

    /** 暗号化対象の項目だけを変換し、未設定値と公開項目を保持することを確認する。 */
    @Test
    void transformsOnlyAnnotatedEntityValues() {
        Crypter crypter = mock(Crypter.class);
        when(crypter.encrypt("original")).thenReturn("encrypted");
        when(crypter.decrypt("encrypted")).thenReturn("original");
        EntityCrypter entityCrypter = new EntityCrypterImpl(crypter);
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
