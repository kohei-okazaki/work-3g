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
import jp.co.ha.api.food.service.MealUpdateApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealUpdateApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealUpdateApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食事更新API<br>
 * 本人の食事記録の更新世代を確認し、食事内容と食品明細をまとめて置き換える。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MealUpdateApiController
        extends BaseAppApiController<MealUpdateApiRequest, MealUpdateApiResponse>
        implements FoodApiErrors {

    /** 食事更新の入出力処理 */
    private final MealUpdateApiService mealUpdateApiService;

    /**
     * 入力検証と食事更新の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param mealUpdateApiService
     *     食事更新の入出力処理
     */
    public MealUpdateApiController(BeanValidator validator,
            MealUpdateApiService mealUpdateApiService) {
        super(validator);
        this.mealUpdateApiService = mealUpdateApiService;
    }

    /**
     * 食事更新を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     * @return 更新した食事IDと更新世代
     */
    @PutMapping("/meals/{meal_id}")
    public ResponseEntity<MealUpdateApiResponse> updateMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("meal_id") long mealId,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new MealUpdateApiRequest();
        request.setMealId(mealId);
        super.validate(request, seqUserId, apiKey);

        mealUpdateApiService.checkRequest(request);
        mealUpdateApiService.validateInput(request, query, contentType, body);

        var response = new MealUpdateApiResponse();
        mealUpdateApiService.execute(request, response);
        return ok(response);
    }
}
