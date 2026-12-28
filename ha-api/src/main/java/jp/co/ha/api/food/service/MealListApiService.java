package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealListApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.MealPage;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.exception.BaseException;

/**
 * 食事履歴一覧取得の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class MealListApiService
        implements BaseAppApiService<MealListApiRequest, MealListApiResponse> {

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
    MealListApiService(FoodApiSupport foodApiSupport,
            MealRequestParser parser,
            MealService mealService) {
        this.foodApiSupport = foodApiSupport;
        this.parser = parser;
        this.mealService = mealService;
    }

    @Override
    public void checkRequest(MealListApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 食事履歴一覧取得の入力を認可後に検証する。
     *
     * @param request
     *     食事履歴一覧取得の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(MealListApiRequest request,
            MultiValueMap<String, String> query, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of("from", "to", "meal_type", "page"));
        parser.require(body == null);
        request.setFrom(foodApiSupport.date(query.getFirst("from")));
        request.setTo(foodApiSupport.date(query.getFirst("to")));
        request.setMealType(query.getFirst("meal_type"));
        request.setPage(parser.page(query));
    }

    @Override
    public void execute(MealListApiRequest request,
            MealListApiResponse response) {
        var result = mealService.history(request.getSeqUserId(), request.getFrom(), request.getTo(),
                request.getMealType(), request.getPage());
        var items = result.items().stream().map(this::summary).toList();
        response.setData(new MealPage(items, result.page(), result.hasNext()));
    }

    /**
     * 履歴には明細の代わりに食品名だけを含める。
     *
     * @param meal
     *     登録した食事
     * @return 一覧用の食事の概要
     */
    private MealPage.Summary summary(MealRecord meal) {
        return new MealPage.Summary(meal.mealId(), meal.revision(), meal.date(), meal.mealType(),
                meal.totals(), meal.sources().stream().map(foodApiSupport::calculated).toList(),
                meal.items().stream().map(item -> item.food().foodName()).toList());
    }
}
