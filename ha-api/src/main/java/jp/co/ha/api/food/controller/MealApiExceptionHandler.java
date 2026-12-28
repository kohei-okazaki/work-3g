package jp.co.ha.api.food.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jp.co.ha.api.exception.RestApiExceptionHandler;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;

/**
 * 食事情報や目標を含み得る例外本文を除き、障害の種類と発生箇所を共通処理へ渡す。
 *
 * @version 1.0.0
 */
@RestControllerAdvice(assignableTypes = {
        MealListApiController.class,
        MealRegistApiController.class,
        MealReferenceApiController.class,
        MealUpdateApiController.class,
        MealDeleteApiController.class,
        MealReuseApiController.class,
        FavoriteFoodListApiController.class,
        FavoriteFoodRegistApiController.class,
        FavoriteFoodDeleteApiController.class,
        NutritionSummaryApiController.class,
        NutritionGoalReferenceApiController.class,
        NutritionGoalUpdateApiController.class
})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class MealApiExceptionHandler {

    /** 一般APIの共通例外処理。 */
    private final RestApiExceptionHandler restApiExceptionHandler;

    /**
     * 共通例外処理を受け取る。
     *
     * @param restApiExceptionHandler
     *     一般APIの共通例外処理
     */
    MealApiExceptionHandler(RestApiExceptionHandler restApiExceptionHandler) {
        this.restApiExceptionHandler = restApiExceptionHandler;
    }

    /**
     * 入力や認可に関する既知のエラーはController内で処理し、その他の障害だけを通知する。
     *
     * @param failure
     *     発生した障害
     * @return 共通の障害応答
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseAppApiResponse> handleException(Exception failure) {
        // 原因例外や抑制例外にも入力値が含まれるため連結しない。
        var sanitized = new Exception(failure.getClass().getName());
        sanitized.setStackTrace(failure.getStackTrace());
        return restApiExceptionHandler.handleException(sanitized);
    }
}
