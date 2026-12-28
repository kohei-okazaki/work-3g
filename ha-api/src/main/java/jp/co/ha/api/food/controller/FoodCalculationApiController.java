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
import jp.co.ha.api.food.service.FoodCalculationApiService;
import jp.co.ha.business.api.healthinfoapp.request.FoodCalculationApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodCalculationApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 栄養成分換算API<br>
 * 指定された可食部の重量に合わせて食品の栄養成分量を換算する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FoodCalculationApiController
        extends BaseAppApiController<FoodCalculationApiRequest, FoodCalculationApiResponse>
        implements FoodApiErrors {

    /** 食品の重量換算の入出力処理 */
    private final FoodCalculationApiService foodCalculationApiService;

    /**
     * 入力検証と食品の重量換算の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param foodCalculationApiService
     *     食品の重量換算の入出力処理
     */
    public FoodCalculationApiController(BeanValidator validator,
            FoodCalculationApiService foodCalculationApiService) {
        super(validator);
        this.foodCalculationApiService = foodCalculationApiService;
    }

    /**
     * 指定した可食部の重量に換算する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @param foodNo
     *     食品番号
     * @param contentType
     *     本文の形式
     * @param body
     *     選択内容の確認値と摂取重量
     * @return 重量換算した成分値と出典
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     */
    @PostMapping("/foods/{food_no}/calculate")
    public ResponseEntity<FoodCalculationApiResponse> calculate(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        var request = new FoodCalculationApiRequest();
        request.setFoodNo(foodNo);
        super.validate(request, seqUserId, apiKey);

        foodCalculationApiService.checkRequest(request);
        foodCalculationApiService.validateInput(request, query, contentType, body);

        var response = new FoodCalculationApiResponse();
        foodCalculationApiService.execute(request, response);
        return ok(response);
    }
}
