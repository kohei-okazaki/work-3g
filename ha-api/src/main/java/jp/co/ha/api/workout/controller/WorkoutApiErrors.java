package jp.co.ha.api.workout.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jp.co.ha.business.api.healthinfoapp.response.InvalidRequestResponse;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.common.exception.BaseException;

/**
 * 運動種目と運動記録の入力・認可エラーを共通形式で返す。
 *
 * @version 1.0.0
 */
public interface WorkoutApiErrors {

    /**
     * 存在や入力の詳細を開示せず、認証情報・メモをログや通知に渡さない。
     *
     * @return 共通の入力エラー形式
     */
    @ExceptionHandler({ WorkoutException.class, BaseException.class, ServletRequestBindingException.class,
            HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class })
    default ResponseEntity<InvalidRequestResponse> invalidRequest() {
        return ResponseEntity.badRequest()
                .body(new InvalidRequestResponse("利用権限または運動の入力内容を確認してください。", null));
    }
}
