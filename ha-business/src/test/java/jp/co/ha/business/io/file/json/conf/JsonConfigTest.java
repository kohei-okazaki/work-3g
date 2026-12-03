package jp.co.ha.business.io.file.json.conf;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;

/**
 * 業務用JSONマッパーがアプリAPIの結果型を公開済みコードに変換することを検証する。
 *
 * @version 1.0.0
 */
public class JsonConfigTest {

    /**
     * DTOから切り出した結果型も、列挙名ではなくアプリAPIの数値文字列で出力することを検証する。
     */
    @Test
    void serializesStandaloneResultCodesUsingApiValues() {
        var json = new JsonConfig().jsonObjectMapper();

        assertEquals("\"0\"", json.writeValueAsString(ResultType.SUCCESS));
        assertEquals("\"1\"", json.writeValueAsString(ResultType.FAILURE));
    }
}
