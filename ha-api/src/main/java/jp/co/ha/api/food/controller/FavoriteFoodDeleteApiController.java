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
import jp.co.ha.api.food.service.FavoriteFoodDeleteApiService;
import jp.co.ha.business.api.healthinfoapp.request.FavoriteFoodDeleteApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FavoriteFoodDeleteApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * よく利用する食品解除API<br>
 * 指定した食品を、本人がよく利用する食品の一覧から外す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FavoriteFoodDeleteApiController
        extends BaseAppApiController<FavoriteFoodDeleteApiRequest, FavoriteFoodDeleteApiResponse>
        implements FoodApiErrors {

    /** よく利用する食品解除の入出力処理 */
    private final FavoriteFoodDeleteApiService favoriteFoodDeleteApiService;

    /**
     * 入力検証とよく利用する食品解除の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param favoriteFoodDeleteApiService
     *     よく利用する食品解除の入出力処理
     */
    public FavoriteFoodDeleteApiController(BeanValidator validator,
            FavoriteFoodDeleteApiService favoriteFoodDeleteApiService) {
        super(validator);
        this.favoriteFoodDeleteApiService = favoriteFoodDeleteApiService;
    }

    /**
     * よく利用する食品解除を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param foodNo
     *     食品番号
     * @param body
     *     要求本文
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     * @return よく利用する食品の解除結果
     */
    @DeleteMapping("/favorite-foods/{food_no}")
    public ResponseEntity<FavoriteFoodDeleteApiResponse> unregisterFavoriteFood(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new FavoriteFoodDeleteApiRequest();
        request.setFoodNo(foodNo);
        super.validate(request, seqUserId, apiKey);

        favoriteFoodDeleteApiService.checkRequest(request);
        favoriteFoodDeleteApiService.validateInput(query, body);

        var response = new FavoriteFoodDeleteApiResponse();
        favoriteFoodDeleteApiService.execute(request, response);
        return ok(response);
    }
}
