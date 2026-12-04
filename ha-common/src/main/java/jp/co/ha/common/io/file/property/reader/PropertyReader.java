package jp.co.ha.common.io.file.property.reader;

import static jp.co.ha.common.exception.CommonErrorCode.*;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Properties;

import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.io.file.property.annotation.Property;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.BeanUtil.AccessorType;
import jp.co.ha.common.util.FileUtil.FileSeparator;

/**
 * Propertyの読み取りクラス
 *
 * @version 1.0.0
 */
public class PropertyReader {

    /** プロパティファイルの読み込み状況と失敗原因を記録するロガー。 */
    private static final Logger LOG = LoggerFactory.getLogger(PropertyReader.class);

    /**
     * 指定したパスのプロパティファイルの読み込みを行う
     *
     * @param path
     *     ファイルパス
     * @param fileName
     *     ファイル名
     * @return ファイルから読み込んだ設定値
     */
    public Properties read(String path, String fileName) {

        LOG.debug("%sの読込 開始".formatted(fileName));

        Properties prop = new Properties();
        try (InputStream is = new FileInputStream(
                path + FileSeparator.SYSTEM.getValue() + fileName)) {
            prop.load(is);
        } catch (FileNotFoundException e) {
            LOG.error("プロパティファイル読込エラー ファイル名=" + fileName, e);
        } catch (IOException e) {
            LOG.error("読込エラー", e);
        } finally {
            LOG.debug("%sの読込 終了".formatted(fileName));
        }
        return prop;
    }

    /**
     * 指定したパスのプロパティを読み取り、対応するBeanを返す
     *
     * @param <T>
     *     プロパティを格納するBeanの型
     * @param path
     *     ファイルパス
     * @param fileName
     *     ファイル名
     * @param clazz
     *     値を設定するBeanのクラス
     * @return 読み込んだ設定値を反映したBean
     * @throws SystemRuntimeException
     *     設定を対応するBeanのフィールドに設定できなかった場合
     */
    public <T> T read(String path, String fileName, Class<T> clazz) {
        Properties prop = read(path, fileName);
        try {
            T t = clazz.getDeclaredConstructor().newInstance();

            for (Field f : BeanUtil.getFieldList(clazz)) {
                if (!f.isAnnotationPresent(Property.class)) {
                    // @Propertyが付与されていないフィールドの場合、次のフィールドへ
                    continue;
                }

                // プロパティファイル.プロパティ名から値を取得
                Object value = prop.get(f.getAnnotation(Property.class).name());
                BeanUtil.getAccessor(f.getName(), clazz, AccessorType.SETTER)
                        .invoke(t, value);
            }
            return t;
        } catch (Exception e) {
            throw new SystemRuntimeException(UNEXPECTED_ERROR, e);
        }
    }

}
