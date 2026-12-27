package jp.co.ha.api.food.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.FavoriteFoodListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FavoriteFoodListApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.FavoritePage;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.MealRecord.Favorite;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.exception.BaseException;

/**
 * よく利用する食品一覧取得の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class FavoriteFoodListApiService
        implements BaseAppApiService<FavoriteFoodListApiRequest, FavoriteFoodListApiResponse> {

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
    FavoriteFoodListApiService(FoodApiSupport foodApiSupport,
            MealRequestParser parser,
            MealService mealService) {
        this.foodApiSupport = foodApiSupport;
        this.parser = parser;
        this.mealService = mealService;
    }

    @Override
    public void checkRequest(FavoriteFoodListApiRequest request) throws BaseException {
        foodApiSupport.authorize(request);
    }

    /**
     * よく利用する食品一覧取得の入力を認可後に検証する。
     *
     * @param request
     *     よく利用する食品一覧取得の要求
     * @param query
     *     同名の複数指定を含むクエリ
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws FoodSelectionException
     *     入力形式が不正な場合
     */
    public void validateInput(FavoriteFoodListApiRequest request,
            MultiValueMap<String, String> query, byte[] body) {
        foodApiSupport.validateQuery(query, Set.of("page"));
        parser.require(body == null);
        request.setPage(parser.page(query));
    }

    @Override
    public void execute(FavoriteFoodListApiRequest request,
            FavoriteFoodListApiResponse response) {
        var result = mealService.favorites(request.getSeqUserId(), request.getPage());
        response.setData(new FavoritePage(foodApiSupport.source(result.source(), false),
                result.items().stream().map(this::favorite).toList(), result.page(), result.hasNext()));
    }

    /**
     * 廃止食品には登録時の名称だけを付ける。
     *
     * @param item
     *     よく利用する食品
     * @return 選択候補
     */
    private FavoritePage.FavoriteFood favorite(Favorite item) {
        return new FavoritePage.FavoriteFood(item.foodNo(), item.registeredName(), item.available(),
                item.available() ? item.food() : null);
    }
}
