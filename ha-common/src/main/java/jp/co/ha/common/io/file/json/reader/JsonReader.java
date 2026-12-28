package jp.co.ha.common.io.file.json.reader;

import static jp.co.ha.common.exception.CommonErrorCode.JSON_MAPPING_ERROR;

import java.io.File;
import java.io.InputStream;

import org.springframework.stereotype.Component;

import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.json.JsonMapper;

/**
 * アプリケーションのJackson設定を使用して、JSONとJavaオブジェクトを相互に変換する。
 *
 * @version 1.0.0
 */
@Component
public class JsonReader {

    /** JSONからJavaオブジェクトへの変換失敗を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(JsonReader.class);

    /** ファイルや入力ストリームからJavaオブジェクトへ変換するリーダー。 */
    private ObjectReader reader;
    /** JavaオブジェクトからJSON文字列へ変換するライター。 */
    private ObjectWriter writer;

    /**
     * Spring BootのJSON変換設定を読み取りと書き込みに適用する。
     *
     * @param mapper
     *     アプリケーションで自動構成されたJSON変換器
     */
    public JsonReader(JsonMapper mapper) {
        this.reader = mapper.reader();
        this.writer = mapper.writer();
    }

    /**
     * 指定されたファイルパスからJavaオブジェクトに変換する
     *
     * @param <T>
     *     JSONの読み込み先となるJavaオブジェクトの型
     * @param path
     *     ファイルパス
     * @param fileName
     *     ファイル名
     * @param clazz
     *     Beanクラス型
     * @return Javaインスタンス。JSONの構文またはマッピングに失敗した場合は {@code null}
     */
    public <T> T read(String path, String fileName, Class<T> clazz) {
        return read(new File(path, fileName), clazz);
    }

    /**
     * 指定されたJSONファイルからJavaオブジェクトに変換する。
     *
     * @param <T>
     *     Beanクラスタイプ
     * @param json
     *     JSONファイル
     * @param clazz
     *     Beanクラス型
     * @return Javaインスタンス。JSONの構文またはマッピングに失敗した場合は {@code null}
     */
    public <T> T read(File json, Class<T> clazz) {
        try {
            return reader.forType(clazz).readValue(json);
        } catch (StreamReadException e) {
            logger.error(json.getName() + "をjavaクラスへのParseに失敗しました", e);
        } catch (DatabindException e) {
            logger.error(json.getName() + "をjavaクラスへのMappingに失敗しました", e);
        }
        return null;
    }

    /**
     * 指定された入力ストリームからJavaオブジェクトに変換する。
     *
     * @param <T>
     *     Beanクラスタイプ
     * @param is
     *     入力Stream
     * @param clazz
     *     Beanクラス型
     * @return Javaインスタンス。JSONの構文またはマッピングに失敗した場合は {@code null}
     */
    public <T> T read(InputStream is, Class<T> clazz) {
        try {
            return reader.forType(clazz).readValue(is);
        } catch (StreamReadException e) {
            logger.error("javaクラスへのParseに失敗しました", e);
        } catch (DatabindException e) {
            logger.error("javaクラスへのMappingに失敗しました", e);
        }
        return null;
    }

    /**
     * 指定されたJavaBeanをJSON文字列に変換する
     *
     * @param bean
     *     JSONに変換するJavaオブジェクト
     * @return JSON文字列
     * @throws SystemRuntimeException
     *     BeanをJSONへ変換できなかった場合
     */
    public String read(Object bean) {
        try {
            return writer.writeValueAsString(bean);
        } catch (JacksonException e) {
            throw new SystemRuntimeException(
                    JSON_MAPPING_ERROR,
                    bean + "をJSON文字列への変換に失敗しました",
                    e);
        }
    }
}
