package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealDetail;
import jp.co.ha.business.api.healthinfoapp.response.MealReferenceApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.exception.BaseException;

/**
 * 食事詳細取得の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class MealReferenceApiService
        implements BaseAppApiService<MealReferenceApiRequest, MealReferenceApiResponse> {

    /** 栄養操作の認可と入出力の共通処理 */
    private final FoodApiSupport foodApiSupport;
    /** 食事とよく利用する食品の入力検証 */
    private final MealRequestParser parser;
    /** 食事とよく利用する食品の業務処理 */
    private final MealService mealService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param foodApiSupport
     *     栄養操作の認可と入出力の共通処理
     * @param parser
     *     食事とよく利用する食品の入力検証
     * @param mealService
     *     食事とよく利用する食品の業務処理
     */
    MealReferenceApiService(FoodApiSupport foodApiSupport,
            MealRequestParser parser,
            MealService mealService) {
        this.foodApiSupport = foodApiSupport;
        this.parser = parser;
        this.mealService = mealService;
    }

    @Override
    public void checkRequest(MealReferenceApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 食事詳細取得の入力を認可後に検証する。
     *
     * @param query
     *     同名の複数指定を含むクエリ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(MultiValueMap<String, String> query, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of());
        parser.require(body == null);
    }

    @Override
    public void execute(MealReferenceApiRequest request,
            MealReferenceApiResponse response) {
        var meal = mealService.detail(request.getSeqUserId(), request.getMealId());
        response.setData(new MealDetail(meal.mealId(), meal.revision(), meal.date(),
                meal.mealType(), meal.totals(), meal.sources().stream().map(foodApiSupport::calculated).toList(),
                meal.memo(), meal.items()));
    }
}
