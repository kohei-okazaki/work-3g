package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.FoodCategoryListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodCategoryList;
import jp.co.ha.business.api.healthinfoapp.response.FoodCategoryListApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.common.exception.BaseException;

/**
 * 食品分類一覧取得の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class FoodCategoryListApiService
        implements BaseAppApiService<FoodCategoryListApiRequest, FoodCategoryListApiResponse> {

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
    FoodCategoryListApiService(FoodApiSupport foodApiSupport,
            FoodReferenceService foodReferenceService) {
        this.foodApiSupport = foodApiSupport;
        this.foodReferenceService = foodReferenceService;
    }

    @Override
    public void checkRequest(FoodCategoryListApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 食品分類一覧取得の入力を認可後に検証する。
     *
     * @param query
     *     同名の複数指定を含むクエリ
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(MultiValueMap<String, String> query) {
        foodApiSupport.validateQuery(query, Set.of());
    }

    @Override
    public void execute(FoodCategoryListApiRequest request,
            FoodCategoryListApiResponse response) {
        var catalog = foodReferenceService.catalog();
        var categories = catalog.categories().stream()
                .map(row -> new FoodCategoryList.Category(row.categoryCode(), row.categoryName()))
                .toList();
        response.setData(new FoodCategoryList(
                foodApiSupport.source(catalog.version(), false), categories));
    }
}
