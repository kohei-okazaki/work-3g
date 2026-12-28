package jp.co.ha.api.food.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.food.service.MealDeleteApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealDeleteApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealDeleteApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食事削除API<br>
 * 本人の食事記録を1件削除し、履歴と栄養情報の集計から除外する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MealDeleteApiController
        extends BaseAppApiController<MealDeleteApiRequest, MealDeleteApiResponse>
        implements FoodApiErrors {

    /** 食事削除の入出力処理 */
    private final MealDeleteApiService mealDeleteApiService;

    /**
     * 入力検証と食事削除の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param mealDeleteApiService
     *     食事削除の入出力処理
     */
    public MealDeleteApiController(BeanValidator validator,
            MealDeleteApiService mealDeleteApiService) {
        super(validator);
        this.mealDeleteApiService = mealDeleteApiService;
    }

    /**
     * 食事削除を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param body
     *     要求本文
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     * @return 食事の削除結果
     */
    @DeleteMapping("/meals/{meal_id}")
    public ResponseEntity<MealDeleteApiResponse> deleteMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("meal_id") long mealId,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new MealDeleteApiRequest();
        request.setMealId(mealId);
        super.validate(request, seqUserId, apiKey);

        mealDeleteApiService.checkRequest(request);
        mealDeleteApiService.validateInput(request, query, body);

        var response = new MealDeleteApiResponse();
        mealDeleteApiService.execute(request, response);
        return ok(response);
    }
}
