package jp.co.ha.api.food.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.food.service.MealRegistApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealRegistApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食事登録API<br>
 * 食品ごとの可食部の重量と栄養成分量を1食分の記録としてまとめて保存する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MealRegistApiController
        extends BaseAppApiController<MealRegistApiRequest, MealRegistApiResponse>
        implements FoodApiErrors {

    /** 食事登録の入出力処理 */
    private final MealRegistApiService mealRegistApiService;

    /**
     * 入力検証と食事登録の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param mealRegistApiService
     *     食事登録の入出力処理
     */
    public MealRegistApiController(BeanValidator validator,
            MealRegistApiService mealRegistApiService) {
        super(validator);
        this.mealRegistApiService = mealRegistApiService;
    }

    /**
     * 食事登録を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     * @return 登録した食事IDと更新世代
     */
    @PostMapping("/meals")
    public ResponseEntity<MealRegistApiResponse> createMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new MealRegistApiRequest();
        super.validate(request, seqUserId, apiKey);

        mealRegistApiService.checkRequest(request);
        mealRegistApiService.validateInput(request, query, contentType, body);

        var response = new MealRegistApiResponse();
        mealRegistApiService.execute(request, response);
        return ok(response);
    }
}
