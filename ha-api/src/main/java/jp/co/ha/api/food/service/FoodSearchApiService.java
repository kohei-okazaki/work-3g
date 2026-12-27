package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.FoodSearchApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodSearchApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.FoodSearchPage;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.common.exception.BaseException;

/**
 * 食品検索の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class FoodSearchApiService
        implements BaseAppApiService<FoodSearchApiRequest, FoodSearchApiResponse> {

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
    FoodSearchApiService(FoodApiSupport foodApiSupport,
            FoodReferenceService foodReferenceService) {
        this.foodApiSupport = foodApiSupport;
        this.foodReferenceService = foodReferenceService;
    }

    @Override
    public void checkRequest(FoodSearchApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 食品検索の入力を認可後に検証する。
     *
     * @param request
     *     食品検索の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(FoodSearchApiRequest request,
            MultiValueMap<String, String> query) {
        foodApiSupport.validateQuery(query, Set.of("name", "category_code", "page", "version_id"));
        request.setName(query.getFirst("name"));
        request.setCategoryCode(query.getFirst("category_code"));
        request.setPage(query.containsKey("page") ? Integer.parseInt(foodApiSupport.digits(query, "page")) : 0);
        request.setVersionId(foodApiSupport.version(query));
    }

    @Override
    public void execute(FoodSearchApiRequest request,
            FoodSearchApiResponse response) {
        var result = foodReferenceService.search(request.getName(), request.getCategoryCode(),
                request.getPage(), request.getVersionId());
        response.setData(new FoodSearchPage(foodApiSupport.source(result.catalog().version(), false),
                result.items(), result.page(), result.hasNext()));
    }
}
