package jp.co.ha.api.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.NutritionSummaryApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.NutritionSummaryApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.NutritionSummaryData;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.common.exception.BaseException;

/**
 * 栄養情報集計の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class NutritionSummaryApiService
        implements BaseAppApiService<NutritionSummaryApiRequest, NutritionSummaryApiResponse> {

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
    NutritionSummaryApiService(FoodApiSupport foodApiSupport,
            NutritionService nutritionService) {
        this.foodApiSupport = foodApiSupport;
        this.nutritionService = nutritionService;
    }

    @Override
    public void checkRequest(NutritionSummaryApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 栄養情報集計の入力を認可後に検証する。
     *
     * @param request
     *     栄養情報集計の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(NutritionSummaryApiRequest request,
            MultiValueMap<String, String> query, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of("period", "date"));
        String period = query.getFirst("period");
        if (body != null || period == null || !Set.of("DAY", "WEEK", "MONTH").contains(period)) {
            throw new FoodSelectionException(INVALID);
        }
        request.setPeriod(Period.valueOf(period));
        request.setDate(foodApiSupport.date(query.getFirst("date")));
    }

    @Override
    public void execute(NutritionSummaryApiRequest request,
            NutritionSummaryApiResponse response) {
        var summary = nutritionService.summary(request.getSeqUserId(), request.getPeriod(), request.getDate());
        response.setData(new NutritionSummaryData(summary.from(), summary.to(),
                summary.recordedDays(), summary.days().size(), summary.totals(), summary.pfc(), summary.days(),
                summary.sources().stream().map(foodApiSupport::calculated).toList()));
    }
}
