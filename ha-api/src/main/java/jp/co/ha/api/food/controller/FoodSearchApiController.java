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
import jp.co.ha.api.food.service.FoodSearchApiService;
import jp.co.ha.business.api.healthinfoapp.request.FoodSearchApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodSearchApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食品検索API<br>
 * 食品名や分類を条件に公開版の食品を検索し、結果をページ単位で返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FoodSearchApiController
        extends BaseAppApiController<FoodSearchApiRequest, FoodSearchApiResponse>
        implements FoodApiErrors {

    /** 食品検索の入出力処理 */
    private final FoodSearchApiService foodSearchApiService;

    /**
     * 入力検証と食品検索の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param foodSearchApiService
     *     食品検索の入出力処理
     */
    public FoodSearchApiController(BeanValidator validator,
            FoodSearchApiService foodSearchApiService) {
        super(validator);
        this.foodSearchApiService = foodSearchApiService;
    }

    /**
     * 食品名と食品群で検索する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 出典と食品検索結果
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     */
    @GetMapping("/foods")
    public ResponseEntity<FoodSearchApiResponse> search(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        var request = new FoodSearchApiRequest();
        super.validate(request, seqUserId, apiKey);

        foodSearchApiService.checkRequest(request);
        foodSearchApiService.validateInput(request, query);

        var response = new FoodSearchApiResponse();
        foodSearchApiService.execute(request, response);
        return ok(response);
    }
}
