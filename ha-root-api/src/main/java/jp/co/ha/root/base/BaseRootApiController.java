package jp.co.ha.root.base;

import java.math.BigDecimal;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.root.base.BaseRootApiResponse.ErrorData;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.type.RootApiResult;
import tools.jackson.databind.exc.InvalidFormatException;

/**
 * RootAPI基底コントローラ<br>
 * RootAPIのすべてのコントローラクラスは本クラスを継承すること
 *
 * @param <T1>
 *     リクエスト
 * @param <T2>
 *     レスポンス
 * @version 1.0.0
 */
@RequestMapping(value = "api/root")
@ControllerAdvice
// Vue.jsからのリクエストを受け付けるため、port=8083のリクエストを許容する
@CrossOrigin(origins = { "http://localhost:8083" })
public abstract class BaseRootApiController<T1 extends BaseRootApiRequest, T2 extends BaseRootApiResponse> {

    /** 管理 API のエラー応答を記録するロガー */
    private static final Logger logger = LoggerFactory
            .getLogger(BaseRootApiController.class);

    /** 一覧 API ごとの 1 ページあたりの表示件数を供給する設定 */
    protected final ApplicationProperties applicationProperties;
    /** 管理 API で発生した異常を Slack に通知するためのコンポーネント */
    protected final SlackApiComponent slack;

    /**
     * 管理 API で共通に使用する設定とエラー通知の依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     */
    protected BaseRootApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack) {
        this.applicationProperties = applicationProperties;
        this.slack = slack;
    }

    /**
     * 日付形式不正例外ハンドラー
     *
     * @param e
     *     例外クラス
     * @return 異常系レスポンス
     */
    @ExceptionHandler(DateTimeParseException.class)
    public ResponseEntity<T2> handleDateTimeParseException(DateTimeParseException e) {

        slack.sendError(ContentType.ROOT, e);

        logger.warn("date format error");

        return ResponseEntity.badRequest().body(getErrorResponse("date format error"));
    }

    /**
     * HttpMessageNotReadable例外ハンドラー<br>
     * API受付時のExceptionクラスの関係で#handleDateTimeParseExceptionを直接ハンドリングできないため
     *
     * @param e
     *     例外クラス
     * @return 異常系レスポンス
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException e) {

        Throwable cause = e.getCause();
        slack.sendError(ContentType.ROOT, e);

        if (cause instanceof InvalidFormatException) {
            InvalidFormatException ife = (InvalidFormatException) cause;

            if (ife.getCause() instanceof DateTimeParseException) {
                // DateTimeParseExceptionの場合
                logger.warn("invalid date format.");

                return ResponseEntity.badRequest()
                        .body(getErrorResponse(
                                "date format error. Please use yyyy/MM/dd."));
            }

            if (ife.getTargetType() == BigDecimal.class
                    || ife.getTargetType() == Integer.class
                    || ife.getTargetType() == Long.class
                    || ife.getTargetType() == Double.class) {
                // BigDecimalなどの数値変換エラー

                logger.warn("invalid number format.");

                return ResponseEntity.badRequest()
                        .body(getErrorResponse(
                                "number format error. Please use numeric value."));
            }

            // 他の型でも InvalidFormatException はここで共通ハンドリング可
        }

        // それ以外はデフォルトの扱いにする
        logger.error("HttpMessageNotReadableException: " + e.getMessage(), e);
        return ResponseEntity.internalServerError()
                .body(getErrorResponse("unexpected error."));
    }

    /**
     * リクエストURL不正例外ハンドラー<br>
     * パスパラメータがおかしい場合もこっち
     *
     * @param e
     *     例外クラス
     * @return 異常系レスポンス
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<T2> handleNoHandlerFoundException(NoHandlerFoundException e) {

        logger.warn("url is illegal", e);

        slack.sendError(ContentType.ROOT, e);

        return ResponseEntity.badRequest().body(getErrorResponse("url is illegal"));
    }

    /**
     * パラメータの型不正例外ハンドラー
     *
     * @param e
     *     例外クラス
     * @return 異常系レスポンス
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<T2> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException e) {

        logger.warn("parameter or url type error.", e);

        slack.sendError(ContentType.ROOT, e);

        return ResponseEntity.badRequest().body(
                getErrorResponse(
                        e.getName() + " is type error. value=" + e.getValue()));
    }

    /**
     * クエリパラメータの妥当性チェック例外ハンドラー
     *
     * @param e
     *     例外クラス
     * @return 異常系レスポンス
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<T2> handleHandlerMethodValidationException(
            HandlerMethodValidationException e) {

        List<String> list = e.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream())
                .map(err -> err.getDefaultMessage())
                .toList();

        T2 response = getErrorResponse();

        for (String message : list) {
            logger.warn("validate error. message=" + message);

            ErrorData errorData = new ErrorData();
            errorData.setMessage(message);
            response.addError(errorData);
        }

        slack.sendError(ContentType.ROOT, e);

        return ResponseEntity.badRequest().body(response);
    }

    /**
     * 妥当性チェック例外ハンドラー
     *
     * @param e
     *     例外クラス
     * @return 異常系レスポンス
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<T2> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException e) {

        T2 response = getErrorResponse();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {

            logger.warn("validate error. name=" + error.getField() + ", message="
                    + error.getDefaultMessage());

            ErrorData errorData = new ErrorData();
            errorData.setMessage(error.getDefaultMessage());
            response.addError(errorData);
        }

        slack.sendError(ContentType.ROOT, e);

        return ResponseEntity.badRequest().body(response);
    }

    /**
     * 欠落した必須クエリパラメーターの名前を使ってエラー応答を返す。
     *
     * @param e
     *     例外クラス
     * @return 異常系レスポンス
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<T2> handleMissingServletRequestParameterException(
            MissingServletRequestParameterException e) {

        T2 response = getErrorResponse();

        ErrorData errorData = new ErrorData();
        errorData.setMessage(e.getParameterName() + " is required");
        response.addError(errorData);
        slack.sendError(ContentType.ROOT, e);

        return ResponseEntity.badRequest().body(response);
    }

    /**
     * メソッド認可の拒否は業務例外と区別し、外部通知を行わない。
     *
     * @return 本文のない権限エラー
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Void> handleAccessDenied() {
        return ResponseEntity.status(403).build();
    }

    /**
     * 以下のエラーハンドリングを行う<br>
     * <ul>
     * <li>アプリケーションエラーの場合、500エラー</li>
     * <li>上記以外の場合、500エラー</li>
     * </ul>
     *
     * @param e
     *     例外クラス
     * @return 異常系レスポンス
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<T2> handleExceptions(Exception e) {

        slack.sendError(ContentType.ROOT, e);

        if (e instanceof BaseException) {
            // アプリケーションエラーの場合
            logger.warn("application error.", e);

            return ResponseEntity.internalServerError()
                    .body(getErrorResponse("application error."));
        }

        logger.error("unexpected error.", e);
        // 予期せぬ例外の場合
        return ResponseEntity.internalServerError()
                .body(getErrorResponse("unexpected error."));
    }

    /**
     * レスポンスを返す
     *
     * @return レスポンス
     */
    protected abstract T2 getResponse();

    /**
     * 正常系レスポンスを返す
     *
     * @return 正常系レスポンス
     */
    protected T2 getSuccessResponse() {

        T2 response = getResponse();
        response.setRootApiResult(RootApiResult.SUCCESS);

        return response;
    }

    /**
     * 異常系レスポンスを返す
     *
     * @param messages
     *     メッセージ(可変引数)
     * @return 異常系レスポンス
     */
    protected T2 getErrorResponse(String... messages) {

        T2 response = getResponse();
        response.setRootApiResult(RootApiResult.FAILURE);

        for (String message : messages) {
            ErrorData errorData = new ErrorData();
            errorData.setMessage(message);
            response.addError(errorData);
        }

        return response;
    }
}
