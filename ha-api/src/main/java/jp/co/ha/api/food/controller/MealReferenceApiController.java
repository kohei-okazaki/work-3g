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
import jp.co.ha.api.food.service.MealReferenceApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealReferenceApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食事詳細取得API<br>
 * 本人の食事記録を1件取得し、登録時の食品、重量、栄養成分量、出典を返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MealReferenceApiController
        extends BaseAppApiController<MealReferenceApiRequest, MealReferenceApiResponse>
        implements FoodApiErrors {

    /** 食事詳細取得の入出力処理 */
    private final MealReferenceApiService mealReferenceApiService;

    /**
     * 入力検証と食事詳細取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param mealReferenceApiService
     *     食事詳細取得の入出力処理
     */
    public MealReferenceApiController(BeanValidator validator,
            MealReferenceApiService mealReferenceApiService) {
        super(validator);
        this.mealReferenceApiService = mealReferenceApiService;
    }

    /**
     * 食事詳細取得を受け付ける。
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
     * @return 本人の食事と明細
     */
    @GetMapping("/meals/{meal_id}")
    public ResponseEntity<MealReferenceApiResponse> getMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("meal_id") long mealId,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new MealReferenceApiRequest();
        request.setMealId(mealId);
        super.validate(request, seqUserId, apiKey);

        mealReferenceApiService.checkRequest(request);
        mealReferenceApiService.validateInput(query, body);

        var response = new MealReferenceApiResponse();
        mealReferenceApiService.execute(request, response);
        return ok(response);
    }
}
