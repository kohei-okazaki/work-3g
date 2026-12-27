package jp.co.ha.api.food.service;

import java.math.BigDecimal;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.FoodReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodDetail;
import jp.co.ha.business.api.healthinfoapp.response.FoodReferenceApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.common.exception.BaseException;

/**
 * 食品詳細取得の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class FoodReferenceApiService
        implements BaseAppApiService<FoodReferenceApiRequest, FoodReferenceApiResponse> {

    /** 栄養操作の認可と入出力の共通処理 */
    private final FoodApiSupport foodApiSupport;
    /** 食品と栄養素の参照・換算 */
    private final FoodReferenceService foodReferenceService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param foodApiSupport
     *     栄養操作の認可と入出力の共通処理
     * @param foodReferenceService
     *     食品と栄養素の参照・換算
     */
    FoodReferenceApiService(FoodApiSupport foodApiSupport,
            FoodReferenceService foodReferenceService) {
        this.foodApiSupport = foodApiSupport;
        this.foodReferenceService = foodReferenceService;
    }

    @Override
    public void checkRequest(FoodReferenceApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 食品詳細取得の入力を認可後に検証する。
     *
     * @param request
     *     食品詳細取得の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(FoodReferenceApiRequest request,
            MultiValueMap<String, String> query) {
        foodApiSupport.validateQuery(query, Set.of("version_id"));
        request.setVersionId(foodApiSupport.version(query));
    }

    @Override
    public void execute(FoodReferenceApiRequest request,
            FoodReferenceApiResponse response) {
        var serving = foodReferenceService.serving(request.getFoodNo(), request.getVersionId(),
                BigDecimal.valueOf(100));
        response.setData(new FoodDetail(
                foodApiSupport.source(serving.version(), false), serving.food(),
                serving.refuseRate(), serving.remarks(), serving.baseNutrients()));
    }
}
