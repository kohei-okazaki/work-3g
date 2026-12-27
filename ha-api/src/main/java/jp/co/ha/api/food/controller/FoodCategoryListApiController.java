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
import jp.co.ha.api.food.service.FoodCategoryListApiService;
import jp.co.ha.business.api.healthinfoapp.request.FoodCategoryListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodCategoryListApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食品分類一覧取得API<br>
 * 食品の検索条件に使える公開中の食品分類を一覧で返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FoodCategoryListApiController
        extends BaseAppApiController<FoodCategoryListApiRequest, FoodCategoryListApiResponse>
        implements FoodApiErrors {

    /** 食品分類一覧取得の入出力処理 */
    private final FoodCategoryListApiService foodCategoryListApiService;

    /**
     * 入力検証と食品分類一覧取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param foodCategoryListApiService
     *     食品分類一覧取得の入出力処理
     */
    public FoodCategoryListApiController(BeanValidator validator,
            FoodCategoryListApiService foodCategoryListApiService) {
        super(validator);
        this.foodCategoryListApiService = foodCategoryListApiService;
    }

    /**
     * 食品群一覧を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 出典と食品分類一覧
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     */
    @GetMapping("/food-categories")
    public ResponseEntity<FoodCategoryListApiResponse> categories(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        var request = new FoodCategoryListApiRequest();
        super.validate(request, seqUserId, apiKey);

        foodCategoryListApiService.checkRequest(request);
        foodCategoryListApiService.validateInput(query);

        var response = new FoodCategoryListApiResponse();
        foodCategoryListApiService.execute(request, response);
        return ok(response);
    }
}
