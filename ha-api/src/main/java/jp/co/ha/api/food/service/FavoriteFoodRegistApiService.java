package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.FavoriteFoodRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FavoriteFoodRegistApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.FavoriteRegistration;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.exception.BaseException;

/**
 * よく利用する食品登録の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class FavoriteFoodRegistApiService
        implements BaseAppApiService<FavoriteFoodRegistApiRequest, FavoriteFoodRegistApiResponse> {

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
    FavoriteFoodRegistApiService(FoodApiSupport foodApiSupport,
            MealRequestParser parser,
            MealService mealService) {
        this.foodApiSupport = foodApiSupport;
        this.parser = parser;
        this.mealService = mealService;
    }

    @Override
    public void checkRequest(FavoriteFoodRegistApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * よく利用する食品登録の入力を認可後に検証する。
     *
     * @param request
     *     よく利用する食品登録の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param contentType
     *     本文のメディアタイプ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(FavoriteFoodRegistApiRequest request,
            MultiValueMap<String, String> query, String contentType, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of());
        var fields = parser.fields(foodApiSupport.read(contentType, body, Object.class), "version_id");
        request.setVersionId(parser.id(fields.get("version_id")));
    }

    @Override
    public void execute(FavoriteFoodRegistApiRequest request,
            FavoriteFoodRegistApiResponse response) {
        mealService.register(request.getSeqUserId(), request.getFoodNo(), request.getVersionId());
        response.setData(new FavoriteRegistration(request.getFoodNo(), true));
    }
}
