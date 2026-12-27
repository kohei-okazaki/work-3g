package jp.co.ha.api.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.common.exception.BaseException;

/**
 * 栄養操作の許可を確認後、期間と目標の入力を解釈し、公開項目に限定して返す。
 *
 * @version 1.0.0
 */
@Service
public class NutritionApiService {

    /** 全項目の明示を求め、項目の欠落による意図しない解除を防ぐ。 */
    private static final Set<String> GOAL_FIELDS = Set.of("energy_kcal", "protein_g", "fat_g", "carbohydrate_g");
    /** 栄養操作の認可と入出力の共通処理 */
    private final FoodApiService foodApiService;
    /** 画面と共有する集計と目標管理 */
    private final NutritionService nutritionService;

    /**
     * 一般APIの共通処理と業務処理を受け取る。
     *
     * @param foodApiService
     *     栄養操作の入出力
     * @param nutritionService
     *     期間集計と目標の適用
     */
    NutritionApiService(FoodApiService foodApiService, NutritionService nutritionService) {
        this.foodApiService = foodApiService;
        this.nutritionService = nutritionService;
    }

    /**
     * 本人の指定期間の集計と日別推移を返す。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用が許可されない場合
     * @throws FoodSelectionException
     *     期間・起点日が不正、または要求本文がある場合
     */
    public String summary(long seqUserId, String apiKey, MultiValueMap<String, String> query, byte[] body)
            throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of("period", "date"));
        String period = query.getFirst("period");
        if (body != null || period == null || !Set.of("DAY", "WEEK", "MONTH").contains(period)) {
            throw new FoodSelectionException(INVALID);
        }
        var summary = nutritionService.summary(seqUserId, Period.valueOf(period),
                foodApiService.date(query.getFirst("date")));
        return foodApiService.success(Map.of("from", summary.from(), "to", summary.to(),
                "recorded_days", summary.recordedDays(), "calendar_days", summary.days().size(),
                "totals", summary.totals(), "pfc", summary.pfc(), "days", summary.days(),
                "sources", summary.sources().stream().map(foodApiService::calculated).toList()));
    }

    /**
     * 指定日に有効な本人の目標を返す。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用が許可されない場合
     * @throws FoodSelectionException
     *     日付が不正、または要求本文がある場合
     */
    public String goals(long seqUserId, String apiKey, MultiValueMap<String, String> query, byte[] body)
            throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of("date"));
        if (body != null) {
            throw new FoodSelectionException(INVALID);
        }
        var date = query.containsKey("date") ? foodApiService.date(query.getFirst("date")) : null;
        return foodApiService.success(nutritionService.goals(seqUserId, date));
    }

    /**
     * 本人の当日以降の目標を確定する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用が許可されない場合
     * @throws FoodSelectionException
     *     項目の過不足、形式または目標値が不正な場合
     */
    public String saveGoals(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            String contentType, byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of());
        Map<?, ?> input = foodApiService.read(contentType, body, Map.class);
        if (!GOAL_FIELDS.equals(input.keySet())) {
            throw new FoodSelectionException(INVALID);
        }
        var goals = new Goals(amount(input.get("energy_kcal")), amount(input.get("protein_g")),
                amount(input.get("fat_g")), amount(input.get("carbohydrate_g")));
        return foodApiService.success(nutritionService.saveGoals(seqUserId, goals));
    }

    /**
     * JSONの数値と明示的な解除だけを受け付ける。
     *
     * @param value
     *     単位を固定した項目の入力値
     * @return 数値。解除時はnull
     * @throws FoodSelectionException
     *     数値・null以外の場合
     */
    private BigDecimal amount(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        throw new FoodSelectionException(INVALID);
    }
}
