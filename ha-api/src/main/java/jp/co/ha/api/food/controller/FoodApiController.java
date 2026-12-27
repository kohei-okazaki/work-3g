package jp.co.ha.api.food.controller;


import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.food.service.FoodApiService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食品の検索、成分の照会と指定重量での換算を受け付ける。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FoodApiController implements FoodApiErrors {

    /** 食品の一般API */
    private final FoodApiService foodApiService;

    /**
     * 食品の一般API用の処理を受け取る。
     *
     * @param foodApiService
     *     食品の一般API
     */
    FoodApiController(FoodApiService foodApiService) {
        this.foodApiService = foodApiService;
    }

    /**
     * 食品群一覧を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    @GetMapping("/food-categories")
    public String categories(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        return foodApiService.categories(seqUserId, apiKey, query);
    }

    /**
     * 食品名と食品群で検索する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    @GetMapping("/foods")
    public String search(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        return foodApiService.search(seqUserId, apiKey, query);
    }

    /**
     * 選択時の版で基準成分を照会する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @param foodNo
     *     食品番号
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    @GetMapping("/foods/{food_no}")
    public String detail(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo) throws BaseException {
        return foodApiService.detail(seqUserId, apiKey, query, foodNo);
    }

    /**
     * 栄養素の名称、単位と精度を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    @GetMapping("/nutrients")
    public String nutrients(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        return foodApiService.nutrients(seqUserId, apiKey, query);
    }

    /**
     * 指定した可食部の重量に換算する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @param foodNo
     *     食品番号
     * @param contentType
     *     本文の形式
     * @param body
     *     選択時の版と摂取重量
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    @PostMapping("/foods/{food_no}/calculate")
    public String calculate(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return foodApiService.calculate(seqUserId, apiKey, query, foodNo, contentType, body);
    }
}
