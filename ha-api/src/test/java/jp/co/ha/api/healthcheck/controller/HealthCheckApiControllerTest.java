package jp.co.ha.api.healthcheck.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jp.co.ha.common.validator.BeanValidator;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * ヘルスチェックの公開URLとJSON応答を検証する。
 *
 * @version 1.0.0
 */
public class HealthCheckApiControllerTest {

    /**
     * APIキーなしのヘルスチェックが成功結果を返すことを確認する。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void respondsWithSuccessWithoutApiKey() throws Exception {
        MockMvcBuilders.standaloneSetup(new HealthCheckApiController(new BeanValidator<>())).build()
                .perform(get("/api/healthcheck").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.result").value("0"));
    }

    /**
     * JSONを受け付けないクライアントには406を返すことを確認する。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void rejectsAnUnsupportedResponseType() throws Exception {
        MockMvcBuilders.standaloneSetup(new HealthCheckApiController(new BeanValidator<>())).build()
                .perform(get("/api/healthcheck").accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable());
    }
}
