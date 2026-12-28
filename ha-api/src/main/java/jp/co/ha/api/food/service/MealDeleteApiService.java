package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealDeleteApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.MealDeleteApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.exception.BaseException;

/**
 * 食事削除の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class MealDeleteApiService
        implements BaseAppApiService<MealDeleteApiRequest, MealDeleteApiResponse> {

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
    MealDeleteApiService(FoodApiSupport foodApiSupport,
            MealRequestParser parser,
            MealService mealService) {
        this.foodApiSupport = foodApiSupport;
        this.parser = parser;
        this.mealService = mealService;
    }

    @Override
    public void checkRequest(MealDeleteApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 食事削除の入力を認可後に検証する。
     *
     * @param request
     *     食事削除の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(MealDeleteApiRequest request,
            MultiValueMap<String, String> query, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of("revision"));
        parser.require(body == null);
        request.setRevision(Long.parseLong(foodApiSupport.digits(query, "revision")));
    }

    @Override
    public void execute(MealDeleteApiRequest request,
            MealDeleteApiResponse response) {
        mealService.delete(request.getSeqUserId(), request.getMealId(), request.getRevision());
        response.setResultType(ResultType.SUCCESS);
    }
}
