package jp.co.ha.api.food.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.food.service.NutritionSummaryApiService;
import jp.co.ha.business.api.healthinfoapp.request.NutritionSummaryApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.NutritionSummaryApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 栄養情報集計API<br>
 * 本人の栄養摂取量を日・週・月の指定単位で集計し、目標との比較結果を返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}/nutrition", produces = MediaType.APPLICATION_JSON_VALUE)
public class NutritionSummaryApiController
        extends BaseAppApiController<NutritionSummaryApiRequest, NutritionSummaryApiResponse>
        implements FoodApiErrors {

    /** 栄養情報集計の入出力処理 */
    private final NutritionSummaryApiService nutritionSummaryApiService;

    /**
     * 入力検証と栄養情報集計の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param nutritionSummaryApiService
     *     栄養情報集計の入出力処理
     */
    public NutritionSummaryApiController(BeanValidator validator,
            NutritionSummaryApiService nutritionSummaryApiService) {
        super(validator);
        this.nutritionSummaryApiService = nutritionSummaryApiService;
    }

    /**
     * 本人の指定期間の集計と日別推移を返す。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @return 指定期間の集計と日別推移
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     */
    @GetMapping("/summary")
    public ResponseEntity<NutritionSummaryApiResponse> summary(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new NutritionSummaryApiRequest();
        super.validate(request, seqUserId, apiKey);

        nutritionSummaryApiService.checkRequest(request);
        nutritionSummaryApiService.validateInput(request, query, body);

        var response = new NutritionSummaryApiResponse();
        nutritionSummaryApiService.execute(request, response);
        return ok(response);
    }
}
