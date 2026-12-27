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
import jp.co.ha.api.food.service.FavoriteFoodListApiService;
import jp.co.ha.business.api.healthinfoapp.request.FavoriteFoodListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FavoriteFoodListApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * よく利用する食品一覧取得API<br>
 * 本人が登録した「よく利用する食品」の一覧と、各食品の現在の利用可否を返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FavoriteFoodListApiController
        extends BaseAppApiController<FavoriteFoodListApiRequest, FavoriteFoodListApiResponse>
        implements FoodApiErrors {

    /** よく利用する食品一覧取得の入出力処理 */
    private final FavoriteFoodListApiService favoriteFoodListApiService;

    /**
     * 入力検証とよく利用する食品一覧取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param favoriteFoodListApiService
     *     よく利用する食品一覧取得の入出力処理
     */
    public FavoriteFoodListApiController(BeanValidator validator,
            FavoriteFoodListApiService favoriteFoodListApiService) {
        super(validator);
        this.favoriteFoodListApiService = favoriteFoodListApiService;
    }

    /**
     * よく利用する食品一覧取得を受け付ける。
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
     * @return よく利用する食品の一覧
     */
    @GetMapping("/favorite-foods")
    public ResponseEntity<FavoriteFoodListApiResponse> listFavoriteFoods(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new FavoriteFoodListApiRequest();
        super.validate(request, seqUserId, apiKey);

        favoriteFoodListApiService.checkRequest(request);
        favoriteFoodListApiService.validateInput(request, query, body);

        var response = new FavoriteFoodListApiResponse();
        favoriteFoodListApiService.execute(request, response);
        return ok(response);
    }
}
