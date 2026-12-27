package jp.co.ha.api.food.service;

import java.math.BigDecimal;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.FoodCalculationApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodCalculation;
import jp.co.ha.business.api.healthinfoapp.response.FoodCalculationApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.common.exception.BaseException;

/**
 * 食品の重量換算の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class FoodCalculationApiService
        implements BaseAppApiService<FoodCalculationApiRequest, FoodCalculationApiResponse> {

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
    FoodCalculationApiService(FoodApiSupport foodApiSupport,
            FoodReferenceService foodReferenceService) {
        this.foodApiSupport = foodApiSupport;
        this.foodReferenceService = foodReferenceService;
    }

    @Override
    public void checkRequest(FoodCalculationApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 食品の重量換算の入力を認可後に検証する。
     *
     * @param request
     *     食品の重量換算の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param contentType
     *     本文のメディアタイプ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(FoodCalculationApiRequest request,
            MultiValueMap<String, String> query, String contentType, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of());
        var input = foodApiSupport.read(contentType, body, Weight.class);
        request.setVersionId(input.versionId());
        request.setWeightG(input.weightG());
    }

    @Override
    public void execute(FoodCalculationApiRequest request,
            FoodCalculationApiResponse response) {
        var serving = foodReferenceService.serving(request.getFoodNo(), request.getVersionId(),
                request.getWeightG());
        response.setData(new FoodCalculation(
                foodApiSupport.calculated(serving.version()), serving.food(),
                serving.weightG(), serving.baseNutrients(), serving.nutrients()));
    }

    /**
     * 重量換算要求。
     *
     * @param versionId
     *     選択時の版
     * @param weightG
     *     可食部の重量（g）
     * @version 1.0.0
     */
    private record Weight(Long versionId, BigDecimal weightG) {
    }
}
