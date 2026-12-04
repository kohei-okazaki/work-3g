package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.util.BeanUtil.AccessorType;

/**
 * Beanのプロパティコピー、アクセサ解決、型引数の取得を検証する。
 *
 * @version 1.0.0
 */
public class BeanUtilTest {

    /**
     * 同じ型の項目にnullをコピーし、異なる型の同名項目を保持することを確認する。
     */
    @Test
    void copiesNullAndLeavesSameNamedFieldWithDifferentType() {
        SourceBean source = new SourceBean();
        source.setActive(true);
        DestinationBean destination = new DestinationBean();
        destination.setLabel("initial label");
        destination.setActive("pending");

        BeanUtil.copy(source, destination);

        assertNull(destination.getLabel());
        assertEquals("pending", destination.getActive());
    }

    /**
     * コピー済みの値と元のインスタンスをコールバックから利用できることを確認する。
     */
    @Test
    void invokesCallbackAfterCopyingProperties() {
        SourceBean source = new SourceBean();
        source.setLabel("original label");
        source.setActive(true);
        SourceBean destination = new SourceBean();

        BeanUtil.copy(source, destination, (copiedSource, copiedDestination) -> {
            assertSame(source, copiedSource);
            assertSame(destination, copiedDestination);
            assertEquals("original label", destination.getLabel());
            assertTrue(destination.isActive());
            destination.setLabel("updated by callback");
        });

        assertEquals("updated by callback", destination.getLabel());
        assertEquals("original label", source.getLabel());
    }

    /**
     * boolean型のアクセサをJavaBean規約に従って取得し、値の読み書きに利用できることを確認する。
     *
     * @throws ReflectiveOperationException
     *     解決したアクセサを実行できない場合
     */
    @Test
    void resolvesAndInvokesBooleanAccessors() throws ReflectiveOperationException {
        SourceBean bean = new SourceBean();
        var setter = BeanUtil.getAccessor("active", SourceBean.class, AccessorType.SETTER);
        var getter = BeanUtil.getAccessor("active", SourceBean.class, AccessorType.GETTER);

        assertEquals("setActive", setter.getName());
        assertEquals("isActive", getter.getName());
        assertEquals(false, getter.invoke(bean));

        setter.invoke(bean, true);

        assertEquals(true, getter.invoke(bean));
    }

    /**
     * 未定義の項目についてアクセサ検索がnullを返すことを確認する。
     */
    @Test
    void returnsNullForAnUnknownProperty() {
        assertNull(BeanUtil.getAccessor("unknown", SourceBean.class, AccessorType.GETTER));
    }

    /**
     * ジェネリック基底クラスの型引数を、既定位置と指定位置から取得できることを確認する。
     */
    @Test
    void resolvesGenericSuperclassArgumentsByPosition() {
        assertSame(String.class, BeanUtil.getParameterType(TextAndNumberPair.class));
        assertSame(Integer.class, BeanUtil.getParameterType(TextAndNumberPair.class, 1));
    }

    /**
     * null判定で空文字列も存在する値として扱うことを確認する。
     */
    @Test
    void distinguishesNullFromAnEmptyValue() {
        assertTrue(BeanUtil.isNull(null));
        assertFalse(BeanUtil.notNull(null));
        assertFalse(BeanUtil.isNull(""));
        assertTrue(BeanUtil.notNull(""));
    }

    /**
     * 通常のラベルとboolean型の状態を持つコピー元Bean。
     *
     * @version 1.0.0
     */
    public static class SourceBean {

        /** nullを含む通常のコピー対象。 */
        private String label;

        /** JavaBean規約でisから始まるgetterを持つ状態。 */
        private boolean active;

        /**
         * コピー対象のラベルを取得する。
         *
         * @return 保存済みのラベル
         */
        public String getLabel() {
            return label;
        }

        /**
         * コピー元またはコピー先で用いるラベルを設定する。
         *
         * @param label
         *     保持するラベル
         */
        public void setLabel(String label) {
            this.label = label;
        }

        /**
         * Beanの状態を取得する。
         *
         * @return 有効ならtrue
         */
        public boolean isActive() {
            return active;
        }

        /**
         * Beanの有効状態を指定する。
         *
         * @param active
         *     有効ならtrue
         */
        public void setActive(boolean active) {
            this.active = active;
        }
    }

    /**
     * コピー元と名前を共有し、状態だけを文字列で保持するコピー先Bean。
     *
     * @version 1.0.0
     */
    public static class DestinationBean {

        /** コピー元と同じ型で上書きされるラベル。 */
        private String label;

        /** 型の異なる同名プロパティのコピー可否を検証する状態。 */
        private String active;

        /**
         * コピー後のラベルを取得する。
         *
         * @return 保存済みのラベル
         */
        public String getLabel() {
            return label;
        }

        /**
         * コピー前の比較に用いるラベルを設定する。
         *
         * @param label
         *     保持するラベル
         */
        public void setLabel(String label) {
            this.label = label;
        }

        /**
         * コピー前後の文字列の状態を取得する。
         *
         * @return 保存済みの状態
         */
        public String getActive() {
            return active;
        }

        /**
         * コピー後も保持される文字列の状態を設定する。
         *
         * @param active
         *     保持する状態
         */
        public void setActive(String active) {
            this.active = active;
        }
    }

    /**
     * 型引数の位置を区別して検証するための基底クラス。
     *
     * @param <A>
     *     先頭の型引数
     * @param <B>
     *     2番目の型引数
     * @version 1.0.0
     */
    public static class GenericPair<A, B> {
    }

    /**
     * 異なる2つの型を指定した型引数解決用の具象クラス。
     *
     * @version 1.0.0
     */
    public static class TextAndNumberPair extends GenericPair<String, Integer> {
    }
}
