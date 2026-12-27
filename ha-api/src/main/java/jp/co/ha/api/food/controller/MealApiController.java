package jp.co.ha.api.food.controller;


import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.food.service.MealApiService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食事・よく利用する食品の操作を受け付ける。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MealApiController implements FoodApiErrors {

    /** 食事の一般API */
    private final MealApiService mealApiService;

    /**
     * 食事の一般API処理を受け取る。
     *
     * @param mealApiService
     *     食事の入出力
     */
    MealApiController(MealApiService mealApiService) {
        this.mealApiService = mealApiService;
    }

    /**
     * 食事履歴一覧取得を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @GetMapping("/meals")
    public String listMeals(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.history(seqUserId, apiKey, query, body);
    }

    /**
     * 食事登録を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @PostMapping("/meals")
    public String createMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.create(seqUserId, apiKey, query, contentType, body);
    }

    /**
     * 食事詳細取得を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @GetMapping("/meals/{meal_id}")
    public String getMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("meal_id") long mealId,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.detail(seqUserId, apiKey, query, mealId, body);
    }

    /**
     * 食事更新を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @PutMapping("/meals/{meal_id}")
    public String updateMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("meal_id") long mealId,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.update(seqUserId, apiKey, query, mealId, contentType, body);
    }

    /**
     * 食事削除を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @DeleteMapping("/meals/{meal_id}")
    public String deleteMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("meal_id") long mealId,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.delete(seqUserId, apiKey, query, mealId, body);
    }

    /**
     * 食事再利用を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @PostMapping("/meals/{meal_id}/reuse")
    public String reuseMeal(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("meal_id") long mealId,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.reuse(seqUserId, apiKey, query, mealId, contentType, body);
    }

    /**
     * よく利用する食品一覧取得を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @GetMapping("/favorite-foods")
    public String listFavoriteFoods(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.favorites(seqUserId, apiKey, query, body);
    }

    /**
     * よく利用する食品登録を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param foodNo
     *     食品番号
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @PutMapping("/favorite-foods/{food_no}")
    public String registerFavoriteFood(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.register(seqUserId, apiKey, query, foodNo, contentType, body);
    }

    /**
     * よく利用する食品解除を受け付ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param foodNo
     *     食品番号
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    @DeleteMapping("/favorite-foods/{food_no}")
    public String unregisterFavoriteFood(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return mealApiService.unregister(seqUserId, apiKey, query, foodNo, body);
    }
}
