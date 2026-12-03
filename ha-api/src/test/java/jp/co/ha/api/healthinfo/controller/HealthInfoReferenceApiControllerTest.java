package jp.co.ha.api.healthinfo.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse.HealthInfo;
import jp.co.ha.business.api.healthinfoapp.service.HealthInfoReferenceService;
import jp.co.ha.common.validator.BeanValidator;

/**
 * 健康情報照会のHTTP入力、サービスの呼び出し順序と公開JSONを検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoReferenceApiControllerTest {

    /**
     * URLの両IDとAPIキーを検証後に引き渡し、照会結果をJSONで返すことを確認する。
     *
     * @throws Exception MVCリクエストまたはサービスの検証に失敗した場合
     */
    @Test
    void passesPathAndHeaderValuesThenReturnsHealthInfo() throws Exception {
        HealthInfoReferenceService service = mock(HealthInfoReferenceService.class);
        String apiKey = "a".repeat(64);
        doAnswer(invocation -> {
            HealthInfoReferenceApiResponse response = invocation.getArgument(1);
            HealthInfo info = new HealthInfo();
            info.setSeqHealthInfoId(17L);
            info.setWeight(new BigDecimal("64.5"));
            response.setHealthInfo(info);
            return null;
        }).when(service).execute(any(), any());

        mvc(service).perform(get("/api/4/healthinfo/17").header("Api-Key", apiKey))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.result").value("0"))
                .andExpect(jsonPath("$.health_info.seq_health_info_id").value(17))
                .andExpect(jsonPath("$.health_info.weight").value(64.5));

        ArgumentCaptor<HealthInfoReferenceApiRequest> captured =
                ArgumentCaptor.forClass(HealthInfoReferenceApiRequest.class);
        var ordered = inOrder(service);
        ordered.verify(service).checkRequest(captured.capture());
        ordered.verify(service).execute(same(captured.getValue()), any());
        assertEquals(4L, captured.getValue().getSeqUserId());
        assertEquals(17L, captured.getValue().getSeqHealthInfoId());
        assertEquals(apiKey, captured.getValue().getApiKey());
    }

    /**
     * APIキーのヘッダーが欠けている場合にサービスを呼び出さず400を返すことを確認する。
     *
     * @throws Exception MVCリクエストの実行に失敗した場合
     */
    @Test
    void rejectsMissingApiKeyBeforeService() throws Exception {
        HealthInfoReferenceService service = mock(HealthInfoReferenceService.class);
        mvc(service).perform(get("/api/4/healthinfo/17"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    /**
     * 実際のリクエストバリデータを使う独立したMVCテスト環境を組み立てる。
     *
     * @param service 健康情報照会サービスのテスト用モック
     * @return 健康情報照会のリクエストを実行する環境
     */
    private MockMvc mvc(HealthInfoReferenceService service) {
        HealthInfoReferenceApiController controller = new HealthInfoReferenceApiController();
        ReflectionTestUtils.setField(controller, "service", service);
        ReflectionTestUtils.setField(controller, "validator",
                new BeanValidator<HealthInfoReferenceApiRequest>());
        return MockMvcBuilders.standaloneSetup(controller).build();
    }
}
