package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.NutrientListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.NutrientList;
import jp.co.ha.business.api.healthinfoapp.response.NutrientListApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.common.exception.BaseException;

/**
 * 栄養素一覧取得の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class NutrientListApiService
        implements BaseAppApiService<NutrientListApiRequest, NutrientListApiResponse> {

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
    NutrientListApiService(FoodApiSupport foodApiSupport,
            FoodReferenceService foodReferenceService) {
        this.foodApiSupport = foodApiSupport;
        this.foodReferenceService = foodReferenceService;
    }

    @Override
    public void checkRequest(NutrientListApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 栄養素一覧取得の入力を認可後に検証する。
     *
     * @param request
     *     栄養素一覧取得の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(NutrientListApiRequest request,
            MultiValueMap<String, String> query) {
        foodApiSupport.validateQuery(query, Set.of("version_id"));
        request.setVersionId(foodApiSupport.version(query));
    }

    @Override
    public void execute(NutrientListApiRequest request,
            NutrientListApiResponse response) {
        var definitions = foodReferenceService.definitions(request.getVersionId());
        var nutrients = definitions.nutrients().stream()
                .map(row -> new NutrientList.Definition(row.nutrientCode(), row.nutrientName(),
                        row.unit(), row.displayScale(), row.displayOrder()))
                .toList();
        response.setData(new NutrientList(
                foodApiSupport.source(definitions.version(), false), nutrients));
    }
}
