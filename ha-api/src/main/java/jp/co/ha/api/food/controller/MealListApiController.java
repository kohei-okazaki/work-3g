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
import jp.co.ha.api.food.service.MealListApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealListApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食事履歴一覧取得API<br>
 * 指定期間の本人の食事履歴を1食単位で返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MealListApiController
        extends BaseAppApiController<MealListApiRequest, MealListApiResponse>
        implements FoodApiErrors {

    /** 食事履歴一覧取得の入出力処理 */
    private final MealListApiService mealListApiService;

    /**
     * 入力検証と食事履歴一覧取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param mealListApiService
     *     食事履歴一覧取得の入出力処理
     */
    public MealListApiController(BeanValidator validator,
            MealListApiService mealListApiService) {
        super(validator);
        this.mealListApiService = mealListApiService;
    }

    /**
     * 食事履歴一覧取得を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     * @return 食事履歴の一覧
     */
    @GetMapping("/meals")
    public ResponseEntity<MealListApiResponse> listMeals(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new MealListApiRequest();
        super.validate(request, seqUserId, apiKey);

        mealListApiService.checkRequest(request);
        mealListApiService.validateInput(request, query, body);

        var response = new MealListApiResponse();
        mealListApiService.execute(request, response);
        return ok(response);
    }
}
