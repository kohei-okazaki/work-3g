package jp.co.ha.api.food.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.food.service.NutritionGoalUpdateApiService;
import jp.co.ha.business.api.healthinfoapp.request.NutritionGoalUpdateApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.NutritionGoalUpdateApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 栄養摂取目標更新API<br>
 * 本人の1日当たりの栄養摂取目標を登録・変更・解除する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}/nutrition", produces = MediaType.APPLICATION_JSON_VALUE)
public class NutritionGoalUpdateApiController
        extends BaseAppApiController<NutritionGoalUpdateApiRequest, NutritionGoalUpdateApiResponse>
        implements FoodApiErrors {

    /** 栄養摂取目標更新の入出力処理 */
    private final NutritionGoalUpdateApiService nutritionGoalUpdateApiService;

    /**
     * 入力検証と栄養摂取目標更新の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param nutritionGoalUpdateApiService
     *     栄養摂取目標更新の入出力処理
     */
    public NutritionGoalUpdateApiController(BeanValidator validator,
            NutritionGoalUpdateApiService nutritionGoalUpdateApiService) {
        super(validator);
        this.nutritionGoalUpdateApiService = nutritionGoalUpdateApiService;
    }

    /**
     * 本人の当日以降の目標を確定する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @return 更新後の摂取目標
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     */
    @PutMapping("/goals")
    public ResponseEntity<NutritionGoalUpdateApiResponse> saveGoals(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new NutritionGoalUpdateApiRequest();
        super.validate(request, seqUserId, apiKey);

        nutritionGoalUpdateApiService.checkRequest(request);
        nutritionGoalUpdateApiService.validateInput(request, query, contentType, body);

        var response = new NutritionGoalUpdateApiResponse();
        nutritionGoalUpdateApiService.execute(request, response);
        return ok(response);
    }
}
