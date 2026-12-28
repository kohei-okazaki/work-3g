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
import jp.co.ha.api.food.service.NutritionGoalReferenceApiService;
import jp.co.ha.business.api.healthinfoapp.request.NutritionGoalReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.NutritionGoalReferenceApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 栄養摂取目標取得API<br>
 * 指定日に有効な本人の1日当たりの栄養摂取目標を返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}/nutrition", produces = MediaType.APPLICATION_JSON_VALUE)
public class NutritionGoalReferenceApiController
        extends BaseAppApiController<NutritionGoalReferenceApiRequest, NutritionGoalReferenceApiResponse>
        implements FoodApiErrors {

    /** 栄養摂取目標取得の入出力処理 */
    private final NutritionGoalReferenceApiService nutritionGoalReferenceApiService;

    /**
     * 入力検証と栄養摂取目標取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param nutritionGoalReferenceApiService
     *     栄養摂取目標取得の入出力処理
     */
    public NutritionGoalReferenceApiController(BeanValidator validator,
            NutritionGoalReferenceApiService nutritionGoalReferenceApiService) {
        super(validator);
        this.nutritionGoalReferenceApiService = nutritionGoalReferenceApiService;
    }

    /**
     * 指定日に有効な本人の目標を返す。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @return 指定日に適用される摂取目標
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     */
    @GetMapping("/goals")
    public ResponseEntity<NutritionGoalReferenceApiResponse> goals(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new NutritionGoalReferenceApiRequest();
        super.validate(request, seqUserId, apiKey);

        nutritionGoalReferenceApiService.checkRequest(request);
        nutritionGoalReferenceApiService.validateInput(request, query, body);

        var response = new NutritionGoalReferenceApiResponse();
        nutritionGoalReferenceApiService.execute(request, response);
        return ok(response);
    }
}
