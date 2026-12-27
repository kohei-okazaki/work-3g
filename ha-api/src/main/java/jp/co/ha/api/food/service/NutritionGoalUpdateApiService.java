package jp.co.ha.api.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.NutritionGoalUpdateApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.NutritionGoalUpdateApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.common.exception.BaseException;

/**
 * 栄養摂取目標更新の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class NutritionGoalUpdateApiService
        implements BaseAppApiService<NutritionGoalUpdateApiRequest, NutritionGoalUpdateApiResponse> {

    /** 全項目の明示を求め、項目の欠落による意図しない解除を防ぐ。 */
    private static final Set<String> GOAL_FIELDS = Set.of("energy_kcal", "protein_g", "fat_g", "carbohydrate_g");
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
    NutritionGoalUpdateApiService(FoodApiSupport foodApiSupport,
            NutritionService nutritionService) {
        this.foodApiSupport = foodApiSupport;
        this.nutritionService = nutritionService;
    }

    @Override
    public void checkRequest(NutritionGoalUpdateApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 栄養摂取目標更新の入力を認可後に検証する。
     *
     * @param request
     *     栄養摂取目標更新の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param contentType
     *     本文のメディアタイプ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(NutritionGoalUpdateApiRequest request,
            MultiValueMap<String, String> query, String contentType, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of());
        Map<?, ?> input = foodApiSupport.read(contentType, body, Map.class);
        if (!GOAL_FIELDS.equals(input.keySet())) {
            throw new FoodSelectionException(INVALID);
        }
        request.setGoals(new Goals(amount(input.get("energy_kcal")), amount(input.get("protein_g")),
                amount(input.get("fat_g")), amount(input.get("carbohydrate_g"))));
    }

    @Override
    public void execute(NutritionGoalUpdateApiRequest request,
            NutritionGoalUpdateApiResponse response) {
        response.setData(nutritionService.saveGoals(request.getSeqUserId(), request.getGoals()));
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
