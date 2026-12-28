package jp.co.ha.common.util;

import java.beans.IntrospectionException;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * Bean系のUtilクラス
 *
 * @version 1.0.0
 */
public class BeanUtil {

    /** リフレクションによるフィールドやアクセサの読み取り失敗を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(BeanUtil.class);

    /**
     * プライベートコンストラクタ
     */
    private BeanUtil() {
    }

    /**
     * <code>src</code>のフィールドを<code>dest</code>のフィールドにコピーする<br>
     * コピー先のクラスと同じフィールド名の場合、コピー元のフィールドに値を設定する
     *
     * @param src
     *     コピー元
     * @param dest
     *     コピー先
     * @see BeanUtil#copy(Object, Object, BiConsumer, String...)
     */
    public static void copy(Object src, Object dest) {
        copy(src, dest, new String[] {});
    }

    /**
     * <code>src</code>のフィールドを<code>dest</code>のフィールドにコピーする<br>
     * コピー先のクラスと同じフィールド名の場合、コピー元のフィールドに値を設定する<br>
     * コピー後に行う処理をfunctionに指定してください
     *
     * @param src
     *     コピー元
     * @param dest
     *     コピー先
     * @param function
     *     コールバック処理
     * @see BeanUtil#copy(Object, Object, BiConsumer, String...)
     */
    public static void copy(Object src, Object dest,
            BiConsumer<Object, Object> function) {
        copy(src, dest, function, new String[] {});
    }

    /**
     * <code>src</code>のフィールドを<code>dest</code>のフィールドにコピーする<br>
     * コピー先のクラスと同じフィールド名の場合、コピー元のフィールドに値を設定する<br>
     * コピー時に無視リストの名前のフィールドの場合、コピーを行わない。
     *
     * @param src
     *     コピー元
     * @param dest
     *     コピー先
     * @param ignores
     *     無視リスト
     * @see BeanUtil#copy(Object, Object, BiConsumer, String...)
     */
    public static void copy(Object src, Object dest, String... ignores) {
        copy(src, dest, null, ignores);
    }

    /**
     * <code>src</code>のフィールドを<code>dest</code>のフィールドにコピーする<br>
     * コピー先のクラスと同じフィールド名の場合、コピー元のフィールドに値を設定する<br>
     * コピー時に無視リストの名前のフィールドの場合、コピーを行わない。
     *
     * @param src
     *     コピー元
     * @param dest
     *     コピー先
     * @param function
     *     コールバック処理
     * @param ignores
     *     無視リスト
     */
    public static void copy(Object src, Object dest,
            BiConsumer<Object, Object> function, String... ignores) {

        // コピー元のクラス型
        Class<?> srcClass = src.getClass();
        // コピー先のクラス型
        Class<?> destClass = dest.getClass();
        try {
            for (Field targetField : BeanUtil.getFieldList(destClass)) {
                if (ignore(targetField.getName(), ignores)) {
                    continue;
                }

                for (Field srcField : BeanUtil.getFieldList(srcClass)) {
                    if (isCopyTarget(srcField, targetField)) {
                        // getter呼び出し
                        Method getter = getAccessor(srcField.getName(), srcClass,
                                AccessorType.GETTER);
                        // setter呼び出し
                        Method setter = getAccessor(srcField.getName(), destClass,
                                AccessorType.SETTER);

                        // 値を設定
                        setter.invoke(dest, getter.invoke(src));
                    }
                }
            }
        } catch (IllegalAccessException e) {
            logger.warn("アクセスに失敗", e);
        } catch (IllegalArgumentException e) {
            logger.warn("不正な引数", e);
        } catch (InvocationTargetException e) {
            logger.warn("フィールドのアクセスに失敗", e);
        }

        if (notNull(function)) {
            function.accept(src, dest);
        }

    }

    /**
     * targetがnullかどうか判定する<br>
     * 判定結果:nullの場合true, それ以外の場合false<br>
     *
     * @param target
     *     検査対象インスタンス
     * @return 判定結果
     */
    public static boolean isNull(Object target) {
        return Objects.isNull(target);
    }

    /**
     * targetがnullでないかどうか判定する<br>
     * 判定結果:nullの場合false, それ以外の場合true<br>
     *
     * @param target
     *     検査対象インスタンス
     * @return 判定結果
     * @see BeanUtil#isNull
     */
    public static boolean notNull(Object target) {
        return !isNull(target);
    }

    /**
     * 直接の親クラスに指定された最初の型引数を取得する。
     *
     * @param clazz
     *     親クラスの型引数を調べる対象クラス
     * @return 親クラスに指定された最初の型引数のクラス
     * @throws ClassCastException
     *     直接の親クラスが型引数を指定していないか、対象の型引数がクラス型でない場合
     * @see #getParameterType(Class, int)
     */
    public static Class<?> getParameterType(Class<?> clazz) {
        return getParameterType(clazz, 0);
    }

    /**
     * 直接の親クラスに指定された型引数を、宣言順の位置で取得する。
     *
     * @param clazz
     *     親クラスの型引数を調べる対象クラス
     * @param position
     *     取得する型引数の位置。先頭は{@code 0}
     * @return 指定した位置に対応する型引数のクラス
     * @throws ClassCastException
     *     直接の親クラスが型引数を指定していないか、対象の型引数がクラス型でない場合
     * @throws ArrayIndexOutOfBoundsException
     *     型引数の範囲外の位置が指定された場合
     */
    public static Class<?> getParameterType(Class<?> clazz, int position) {
        ParameterizedType paramType = (ParameterizedType) clazz.getGenericSuperclass();
        return (Class<?>) paramType.getActualTypeArguments()[position];
    }

    /**
     * 指定したクラス型のフィールドをリストで返す
     *
     * @param clazz
     *     クラス型
     * @return フィールドのリスト
     */
    public static List<Field> getFieldList(Class<?> clazz) {
        List<Field> fieldList = new ArrayList<>();
        Class<?> tmpClass = clazz;
        while (BeanUtil.notNull(tmpClass)) {
            fieldList.addAll(Arrays.asList(tmpClass.getDeclaredFields()));
            tmpClass = tmpClass.getSuperclass();
        }
        return fieldList;
    }

    /**
     * 指定したclazzのfieldNameのアクセサを返す
     *
     * @param fieldName
     *     フィールド名
     * @param clazz
     *     クラス
     * @param type
     *     読み取り用または書き込み用を表すアクセサの種別
     * @return アクセサメソッド。recordの書き込み要求や該当する項目がない場合はnull
     */
    public static Method getAccessor(String fieldName, Class<?> clazz,
            AccessorType type) {
        if (clazz.isRecord()) {
            if (type == AccessorType.SETTER) {
                return null;
            }
            return Arrays.stream(clazz.getRecordComponents())
                    .filter(component -> component.getName().equals(fieldName))
                    .map(RecordComponent::getAccessor)
                    .findFirst().orElse(null);
        }
        Method accessor = null;
        try {
            PropertyDescriptor pd = new PropertyDescriptor(fieldName, clazz);
            switch (type) {
            case SETTER:
                accessor = pd.getWriteMethod();
                break;
            case GETTER:
                accessor = pd.getReadMethod();
                break;
            default:
                logger.error("AccessTypeの指定が不正です。accessType = " + type);
                break;
            }
        } catch (IntrospectionException e) {
            logger.warn("メソッドがみつかりません。 clazz=" + clazz + ", fieldName=" + fieldName
                    + ", type=" + type, e);
        }
        return accessor;
    }

    /**
     * コピー時にコピーを行わないfieldかどうかを判定する<br>
     * 以下の場合、そのfieldではコピーを行わない<br>
     * <ul>
     * <li><code>fieldName</code>が"serialVersionUID"の場合</li>
     * <li><code>fieldName</code>がignoresに含まれている場合</li>
     * </ul>
     *
     * @param fieldName
     *     フィールド名
     * @param ignores
     *     無視リスト
     * @return 判定結果
     */
    private static boolean ignore(String fieldName, String... ignores) {
        return "serialVersionUID".equals(fieldName)
                || Arrays.asList(ignores).contains(fieldName);
    }

    /**
     * コピー対象かどうか判定する
     *
     * @param src
     *     Field コピー元のフィールド
     * @param dest
     *     Field コピー先のフィールド
     * @return 判定結果
     */
    private static boolean isCopyTarget(Field src, Field dest) {
        String srcFieldName = src.getName();
        Class<?> sourcefieldType = src.getType();
        String destFieldName = dest.getName();
        Class<?> targetFieldType = dest.getType();
        return destFieldName.equals(srcFieldName)
                && targetFieldType.equals(sourcefieldType);
    }

    /**
     * メソッドのアクセス列挙
     *
     * @see BeanUtil#getAccessor(String, Class, AccessorType)
     * @version 1.0.0
     */
    public static enum AccessorType {
        /** フィールドの内容を設定するアクセサ種別。 */
        SETTER,
        /** フィールドの内容を取得するアクセサ種別。 */
        GETTER;
    }

}
