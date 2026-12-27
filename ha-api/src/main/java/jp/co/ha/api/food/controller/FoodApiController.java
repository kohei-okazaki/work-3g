package jp.co.ha.api.food.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jp.co.ha.api.food.service.FoodApiService;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 食品の検索、成分の照会と指定重量での換算を受け付ける。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class FoodApiController {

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
     * @param userId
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
            @PathVariable("seq_user_id") long userId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        return foodApiService.categories(userId, apiKey, query);
    }

    /**
     * 食品名と食品群で検索する。
     *
     * @param userId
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
            @PathVariable("seq_user_id") long userId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        return foodApiService.search(userId, apiKey, query);
    }

    /**
     * 選択時の版で基準成分を照会する。
     *
     * @param userId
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
            @PathVariable("seq_user_id") long userId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo) throws BaseException {
        return foodApiService.detail(userId, apiKey, query, foodNo);
    }

    /**
     * 栄養素の名称、単位と精度を取得する。
     *
     * @param userId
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
            @PathVariable("seq_user_id") long userId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query) throws BaseException {
        return foodApiService.nutrients(userId, apiKey, query);
    }

    /**
     * 指定した可食部の重量に換算する。
     *
     * @param userId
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
            @PathVariable("seq_user_id") long userId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam MultiValueMap<String, String> query,
            @PathVariable("food_no") String foodNo,
            @RequestHeader(name = HttpHeaders.CONTENT_TYPE, required = false) String contentType,
            @RequestBody(required = false) byte[] body) throws BaseException {
        return foodApiService.calculate(userId, apiKey, query, foodNo, contentType, body);
    }

    /**
     * 権限不足、対象なしと入力エラーは共通応答にまとめる。
     *
     * @param failure
     *     利用判定または検証の失敗
     * @return 認証後の公開状態だけ再選択の理由を含む異常応答
     */
    @ExceptionHandler({ FoodSelectionException.class, BaseException.class, ServletRequestBindingException.class,
            HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class, NumberFormatException.class })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> invalidRequest(Exception failure) {
        var error = new LinkedHashMap<String, String>();
        error.put("code", "CW0017");
        error.put("detail", "利用権限または入力内容を確認してください。");
        if (failure instanceof FoodSelectionException selection
                && selection.reason() != FoodSelectionException.Reason.INVALID) {
            error.put("reason", selection.reason().name());
        }
        return Map.of("result", "1", "error", error);
    }
}
