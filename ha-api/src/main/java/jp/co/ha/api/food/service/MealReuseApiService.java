package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.MealReuseApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.MealDraft;
import jp.co.ha.business.api.healthinfoapp.response.MealReuseApiResponse;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.MealRecord.Candidate;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.exception.BaseException;

/**
 * 食事再利用の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class MealReuseApiService
        implements BaseAppApiService<MealReuseApiRequest, MealReuseApiResponse> {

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
    MealReuseApiService(FoodApiSupport foodApiSupport,
            MealRequestParser parser,
            MealService mealService) {
        this.foodApiSupport = foodApiSupport;
        this.parser = parser;
        this.mealService = mealService;
    }

    @Override
    public void checkRequest(MealReuseApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * 食事再利用の入力を認可後に検証する。
     *
     * @param request
     *     食事再利用の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param contentType
     *     本文のメディアタイプ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(MealReuseApiRequest request,
            MultiValueMap<String, String> query, String contentType, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of());
        var fields = parser.fields(foodApiSupport.read(contentType, body, Object.class), "date", "meal_type");
        request.setDate(foodApiSupport.date(fields.get("date")));
        request.setMealType(parser.text(fields.get("meal_type")));
    }

    @Override
    public void execute(MealReuseApiRequest request,
            MealReuseApiResponse response) {
        var draft = mealService.reuse(request.getSeqUserId(), request.getMealId(), request.getDate(),
                request.getMealType());
        response.setData(new MealDraft(draft.date(), draft.mealType(),
                foodApiSupport.calculated(draft.source()), draft.items().stream().map(this::candidate).toList()));
    }

    /**
     * 再利用できる食品だけに現行版の成分を付ける。
     *
     * @param item
     *     下書きの明細
     * @return 再利用候補
     */
    private MealDraft.Candidate candidate(Candidate item) {
        return new MealDraft.Candidate(item.foodNo(), item.weightG(), item.previousVersionId(),
                item.previousName(), item.available(), item.available() ? item.food() : null,
                item.available() ? item.nutrients() : null);
    }
}
