package jp.co.ha.common.io.encodeanddecode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.UnsupportedEncodingException;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.encodeanddecode.annotation.Base64;
import jp.co.ha.common.io.encodeanddecode.annotation.Sha256;
import jp.co.ha.common.io.encodeanddecode.annotation.Url;
import jp.co.ha.common.type.Charset;

/**
 * エンコーダーの修飾子と入出力形式を検証する。
 *
 * @version 1.0.0
 */
public class EncodingContractTest {

    /**
     * 修飾子で選択したコーデックがUTF-8で処理し、SHA-256の既知値に一致することを確認する。
     *
     * @throws UnsupportedEncodingException
     *     テスト用の文字コードが使用できない場合
     * @throws BaseException
     *     テスト値をハッシュ化できない場合
     */
    @Test
    void injectsEachEncoderByQualifier() throws UnsupportedEncodingException, BaseException {
        try (var context = new AnnotationConfigApplicationContext(
                Base64EncodeAndDecoder.class, UrlEncodeAndDecoder.class,
                Sha256HashEncoder.class, EncoderClient.class)) {
            EncoderClient client = context.getBean(EncoderClient.class);
            assertEquals("44GC", client.base64.encode("あ", Charset.UTF_8));
            assertEquals("あ", client.base64.decode("44GC", Charset.UTF_8));
            assertThrows(IllegalArgumentException.class, () -> client.base64.decode("?", Charset.UTF_8));
            assertEquals("%E3%81%82+%26", client.url.encode("あ &", Charset.UTF_8));
            assertEquals("あ &", client.url.decode("%E3%81%82+%26", Charset.UTF_8));
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                    client.sha256.encode("ab", "c"));
            assertNotEquals(client.sha256.encode("ab", "c"), client.sha256.encode("ab", "d"));
        }
    }

    /**
     * 紛らわしい型のBeanを修飾子で区別する検証用の依存先。
     *
     * @version 1.0.0
     */
    public static class EncoderClient {
        /** Base64変換にだけ利用するコーデック。 */
        private final BaseEncodeAndDecoder base64;
        /** URLのパラメーターに利用するコーデック。 */
        private final BaseEncodeAndDecoder url;
        /** ソルト付きのSHA-256ハッシュに利用するエンコーダー。 */
        private final HashEncoder sha256;

        /**
         * 検証対象の Bean を、指定した実装で初期化する。
         *
         * @param base64
         *     Base64変換にだけ利用するコーデック。
         * @param url
         *     URLのパラメーターに利用するコーデック。
         * @param sha256
         *     ソルト付きのSHA-256ハッシュに利用するエンコーダー。
         */
        public EncoderClient(@Base64 BaseEncodeAndDecoder base64, @Url BaseEncodeAndDecoder url,
                @Sha256 HashEncoder sha256) {
            this.base64 = base64;
            this.url = url;
            this.sha256 = sha256;
        }
    }
}
