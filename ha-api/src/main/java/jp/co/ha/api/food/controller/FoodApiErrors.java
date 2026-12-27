package jp.co.ha.api.food.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.common.exception.BaseException;

/**
 * 食品と食事のAPIで認可・入力エラーの応答を統一する。
 *
 * @version 1.0.0
 */
public interface FoodApiErrors {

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
    default Map<String, Object> invalidRequest(Exception failure) {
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
