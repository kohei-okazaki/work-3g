package jp.co.ha.api.food.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.food.service.NutritionApiService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 栄養情報の集計と摂取目標の操作を受け付ける。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}/nutrition", produces = MediaType.APPLICATION_JSON_VALUE)
public class NutritionApiController implements FoodApiErrors {

    /** 栄養情報の一般API */
    private final NutritionApiService nutritionApiService;

    /**
     * 栄養情報の入出力処理を受け取る。
     *
     * @param nutritionApiService
     *     集計と目標管理の入出力
     */
    NutritionApiController(NutritionApiService nutritionApiService) {
        this.nutritionApiService = nutritionApiService;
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
     */
    @GetMapping("/summary")
    public String summary(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return nutritionApiService.summary(seqUserId, apiKey, query, body);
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
     */
    @GetMapping("/goals")
    public String goals(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return nutritionApiService.goals(seqUserId, apiKey, query, body);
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
     */
    @PutMapping("/goals")
    public String saveGoals(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return nutritionApiService.saveGoals(seqUserId, apiKey, query, contentType, body);
    }
}
