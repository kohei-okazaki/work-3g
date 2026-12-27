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
import jp.co.ha.api.food.service.NutrientListApiService;
import jp.co.ha.business.api.healthinfoapp.request.NutrientListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.NutrientListApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 栄養素一覧取得API<br>
 * 栄養素ごとの表示名、単位、表示桁数を一覧で返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class NutrientListApiController
        extends BaseAppApiController<NutrientListApiRequest, NutrientListApiResponse>
        implements FoodApiErrors {

    /** 栄養素一覧取得の入出力処理 */
    private final NutrientListApiService nutrientListApiService;

    /**
     * 入力検証と栄養素一覧取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param nutrientListApiService
     *     栄養素一覧取得の入出力処理
     */
    public NutrientListApiController(BeanValidator validator,
            NutrientListApiService nutrientListApiService) {
        super(validator);
        this.nutrientListApiService = nutrientListApiService;
    }

    /**
     * 栄養素の名称、単位と精度を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 出典と栄養素の定義一覧
     * @throws BaseException
     *     入力検証または利用判定に失敗した場合
     */
    @GetMapping("/nutrients")
    public ResponseEntity<NutrientListApiResponse> nutrients(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        var request = new NutrientListApiRequest();
        super.validate(request, seqUserId, apiKey);

        nutrientListApiService.checkRequest(request);
        nutrientListApiService.validateInput(request, query);

        var response = new NutrientListApiResponse();
        nutrientListApiService.execute(request, response);
        return ok(response);
    }
}
