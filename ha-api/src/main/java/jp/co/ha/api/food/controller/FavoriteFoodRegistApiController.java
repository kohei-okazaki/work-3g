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
import jp.co.ha.api.food.service.FavoriteFoodRegistApiService;
import jp.co.ha.business.api.healthinfoapp.request.FavoriteFoodRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FavoriteFoodRegistApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * よく利用する食品登録API<br>
 * 指定した公開中の食品を、本人がよく利用する食品として登録する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FavoriteFoodRegistApiController
        extends BaseAppApiController<FavoriteFoodRegistApiRequest, FavoriteFoodRegistApiResponse>
        implements FoodApiErrors {

    /** よく利用する食品登録の入出力処理 */
    private final FavoriteFoodRegistApiService favoriteFoodRegistApiService;

    /**
     * 入力検証とよく利用する食品登録の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param favoriteFoodRegistApiService
     *     よく利用する食品登録の入出力処理
     */
    public FavoriteFoodRegistApiController(BeanValidator validator,
            FavoriteFoodRegistApiService favoriteFoodRegistApiService) {
        super(validator);
        this.favoriteFoodRegistApiService = favoriteFoodRegistApiService;
    }

    /**
     * よく利用する食品登録を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param foodNo
     *     食品番号
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     * @return よく利用する食品の登録結果
     */
    @PutMapping("/favorite-foods/{food_no}")
    public ResponseEntity<FavoriteFoodRegistApiResponse> registerFavoriteFood(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new FavoriteFoodRegistApiRequest();
        request.setFoodNo(foodNo);
        super.validate(request, seqUserId, apiKey);

        favoriteFoodRegistApiService.checkRequest(request);
        favoriteFoodRegistApiService.validateInput(request, query, contentType, body);

        var response = new FavoriteFoodRegistApiResponse();
        favoriteFoodRegistApiService.execute(request, response);
        return ok(response);
    }
}
