package jp.co.ha.api.food.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.food.service.FoodReferenceApiService;
import jp.co.ha.business.api.healthinfoapp.request.FoodReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodReferenceApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食品詳細取得API<br>
 * 指定した食品の調理状態や基準重量当たりの栄養成分を返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FoodReferenceApiController
        extends BaseAppApiController<FoodReferenceApiRequest, FoodReferenceApiResponse>
        implements FoodApiErrors {

    /** 食品詳細取得の入出力処理 */
    private final FoodReferenceApiService foodReferenceApiService;

    /**
     * 入力検証と食品詳細取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param foodReferenceApiService
     *     食品詳細取得の入出力処理
     */
    public FoodReferenceApiController(BeanValidator validator,
            FoodReferenceApiService foodReferenceApiService) {
        super(validator);
        this.foodReferenceApiService = foodReferenceApiService;
    }

    /**
     * 選択時の版で基準成分を照会する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @param foodNo
     *     食品番号
     * @return 食品の詳細と基準量当たりの成分値
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     */
    @GetMapping("/foods/{food_no}")
    public ResponseEntity<FoodReferenceApiResponse> detail(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo) throws BaseException {
        var request = new FoodReferenceApiRequest();
        request.setFoodNo(foodNo);
        super.validate(request, seqUserId, apiKey);

        foodReferenceApiService.checkRequest(request);
        foodReferenceApiService.validateInput(request, query);

        var response = new FoodReferenceApiResponse();
        foodReferenceApiService.execute(request, response);
        return ok(response);
    }
}
