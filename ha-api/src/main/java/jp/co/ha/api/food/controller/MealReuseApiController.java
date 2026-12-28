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
import jp.co.ha.api.food.service.MealReuseApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealReuseApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealReuseApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食事再利用API<br>
 * 本人の過去の食事記録をもとに、新しい食事を登録するための下書きを返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MealReuseApiController
        extends BaseAppApiController<MealReuseApiRequest, MealReuseApiResponse>
        implements FoodApiErrors {

    /** 食事再利用の入出力処理 */
    private final MealReuseApiService mealReuseApiService;

    /**
     * 入力検証と食事再利用の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param mealReuseApiService
     *     食事再利用の入出力処理
     */
    public MealReuseApiController(BeanValidator validator,
            MealReuseApiService mealReuseApiService) {
        super(validator);
        this.mealReuseApiService = mealReuseApiService;
    }

    /**
     * 食事再利用を受け付ける。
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
     * @return 現在のマスタで再計算した下書き
     */
    @PostMapping("/meals/{meal_id}/reuse")
    public ResponseEntity<MealReuseApiResponse> reuseMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("meal_id") long mealId,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new MealReuseApiRequest();
        request.setMealId(mealId);
        super.validate(request, seqUserId, apiKey);

        mealReuseApiService.checkRequest(request);
        mealReuseApiService.validateInput(request, query, contentType, body);

        var response = new MealReuseApiResponse();
        mealReuseApiService.execute(request, response);
        return ok(response);
    }
}
