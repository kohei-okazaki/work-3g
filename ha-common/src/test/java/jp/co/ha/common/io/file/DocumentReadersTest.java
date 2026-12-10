package jp.co.ha.common.io.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.io.file.json.reader.JsonReader;
import jp.co.ha.common.io.file.property.annotation.Property;
import jp.co.ha.common.io.file.property.reader.PropertyReader;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * プロパティとJSONの読み込み、マッピング、異常入力に対する結果を検証する。
 *
 * @version 1.0.0
 */
public class DocumentReadersTest {

    /**
     * 注釈で指定されたプロパティーだけがBeanへ反映されることを確認する。
     *
     * @param directory
     *     テスト用の書き込み先
     * @throws IOException
     *     テストファイルを書き込めない場合
     */
    @Test
    void bindsOnlyAnnotatedProperties(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("sample.properties");
        Files.writeString(file, "feature.name=enabled\ninternal=ignored\n",
                StandardCharsets.ISO_8859_1);

        PropertyReader reader = new PropertyReader();
        Settings settings = reader.read(directory.toString(), file.getFileName().toString(), Settings.class);
        assertEquals("enabled", settings.getName());
        assertEquals("default", settings.internal);
        assertEquals("ignored", reader.read(directory.toString(), file.getFileName().toString())
                .getProperty("internal"));
    }

    /**
     * ファイルとストリームを変換し、構文エラーや型の不一致では {@code null} を返すことを確認する。
     *
     * @param directory
     *     テスト用の書き込み先
     * @throws IOException
     *     テストファイルを書き込めない場合
     */
    @Test
    void readsJsonFromFileAndStreamAndHandlesMalformedInput(@TempDir Path directory) throws IOException {
        JsonReader reader = new JsonReader(JsonMapper.builder().build());
        Document expected = new Document("日本語", 2);
        String json = reader.read(expected);
        Path source = Files.writeString(directory.resolve("test.json"), json);

        assertEquals(expected, reader.read(source.toFile(), Document.class));
        assertEquals(expected, reader.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)),
                Document.class));
        assertNull(reader.read(new ByteArrayInputStream("{".getBytes(StandardCharsets.UTF_8)), Document.class));
        Path invalidCount = Files.writeString(directory.resolve("invalid.json"), """
                {"label":"日本語","count":"無効"}
                """);
        assertNull(reader.read(invalidCount.toFile(), Document.class));
    }

    /**
     * JSONを生成できないオブジェクトは、既存のJSON変換エラーコードで通知することを確認する。
     */
    @Test
    void reportsJsonMappingErrorWhenWritingFails() {
        JsonReader reader = new JsonReader(JsonMapper.builder()
                .enable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
                .build());

        var exception = assertThrows(SystemRuntimeException.class, () -> reader.read(new Object()));
        assertEquals(CommonErrorCode.JSON_MAPPING_ERROR, exception.getErrorCode());
    }

    /**
     * ファイル上のキー名と異なる項目を持つ設定例。
     *
     * @version 1.0.0
     */
    public static class Settings {
        /** 外部設定で上書きする機能名。 */
        @Property(name = "feature.name")
        private String name;
        /** 外部設定から上書きされない内部値。 */
        private String internal = "default";

        /**
         * 設定ファイルから読み込んだ名前を取得する。
         *
         * @return ファイルから読み込んだ機能名
         */
        public String getName() {
            return name;
        }

        /**
         * 設定ファイルから取得した名前を保持する。
         *
         * @param name
         *     外部ファイルで指定された機能名
         */
        public void setName(String name) {
            this.name = name;
        }
    }

    /**
     * UTF-8の文字列と数値を保持するJSON確認用の型。
     *
     * @param label
     *     文書名
     * @param count
     *     件数
     * @version 1.0.0
     */
    public record Document(String label, int count) {
    }
}
