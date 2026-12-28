package jp.co.ha.api.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.NutritionGoalReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.NutritionGoalReferenceApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.common.exception.BaseException;

/**
 * 栄養摂取目標取得の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class NutritionGoalReferenceApiService
        implements BaseAppApiService<NutritionGoalReferenceApiRequest, NutritionGoalReferenceApiResponse> {

    /** 栄養操作の認可と入出力の共通処理 */
    private final FoodApiSupport foodApiSupport;
    /** 栄養の集計と目標管理 */
    private final NutritionService nutritionService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param foodApiSupport
     *     栄養操作の認可と入出力の共通処理
     * @param nutritionService
     *     栄養の集計と目標管理
     */
    NutritionGoalReferenceApiService(FoodApiSupport foodApiSupport,
            NutritionService nutritionService) {
        this.foodApiSupport = foodApiSupport;
        this.nutritionService = nutritionService;
    }

    @Override
    public void checkRequest(NutritionGoalReferenceApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 栄養摂取目標取得の入力を認可後に検証する。
     *
     * @param request
     *     栄養摂取目標取得の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(NutritionGoalReferenceApiRequest request,
            MultiValueMap<String, String> query, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of("date"));
        if (body != null) {
            throw new FoodSelectionException(INVALID);
        }
        request.setDate(query.containsKey("date") ? foodApiSupport.date(query.getFirst("date")) : null);
    }

    @Override
    public void execute(NutritionGoalReferenceApiRequest request,
            NutritionGoalReferenceApiResponse response) {
        response.setData(nutritionService.goals(request.getSeqUserId(), request.getDate()));
    }
}
