package jp.co.ha.api.exception;

import static jp.co.ha.common.exception.CommonErrorCode.JSON_FORMAT_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.JSON_PARSE_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.VALIDATE_ERROR;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ErrorInfo;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseAppError;
import jp.co.ha.common.exception.BaseExceptionHandler;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.exc.InvalidFormatException;

/**
 * 健康管理APIの例外を共通のJSONエラー応答に変換する。例外の詳細をSlackへ通知し、ログに記録する。
 *
 * @version 1.0.0
 */
@RestControllerAdvice
public class RestApiExceptionHandler extends BaseExceptionHandler {

    /** API の例外とエラー応答を記録するロガー */
    private static final Logger logger = LoggerFactory
            .getLogger(RestApiExceptionHandler.class);
    /** API の異常終了を Slack に通知するためのコンポーネント */
    private final SlackApiComponent slack;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param messageSource
     *     エラーコードに対応する応答メッセージを解決するメッセージソース。
     * @param slack
     *     API の異常終了を Slack に通知するためのコンポーネント
     */
    public RestApiExceptionHandler(MessageSource messageSource, SlackApiComponent slack) {
        super(messageSource);
        this.slack = slack;
    }

    /**
     * 例外をアプリケーションのエラーコードに対応付け、障害の詳細をSlackに通知する。
     *
     * @param e
     *     APIで発生した例外
     * @return 失敗区分と外部公開用のエラーコードを含む応答
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(code = HttpStatus.BAD_REQUEST)
    public BaseAppApiResponse handleException(Exception e) {

        slack.send(ContentType.API, super.getLogErrorMessage(e));
        slack.sendError(ContentType.API, e);

        BaseAppError appError = getAppError(e);

        // 例外からレスポンスを作成
        BaseAppApiResponse response = new BaseAppApiResponse();
        response.setResultType(ResultType.FAILURE);
        ErrorInfo error = new ErrorInfo();
        error.setOuterErrorCode(appError.getErrorCode().getOuterErrorCode());
        error.setDetail(appError.getDetail());
        response.setErrorInfo(error);

        // 例外のログレベルからログを出力
        switch (appError.getErrorCode().getLogLevel()) {
        case WARN:
            logger.warnBean(response, (Exception) appError);
            break;
        case ERROR:
            logger.errorBean(response, (Exception) appError);
            break;
        default:
            // WARNとERROR以外は何もしない
            break;
        }

        return response;
    }

    @Override
    protected BaseAppError getAppError(Exception e) {

        BaseAppError error = null;
        if (e instanceof InvalidFormatException) {
            InvalidFormatException ife = (InvalidFormatException) e;
            error = new ApiException(JSON_FORMAT_ERROR, ife.getValue() + "はリクエスト形式エラーです",
                    e);
        } else if (e instanceof StreamReadException) {
            error = new ApiException(JSON_PARSE_ERROR, "JSON形式ではありません", e);
        } else if (e instanceof JacksonException) {
            error = new ApiException(JSON_PARSE_ERROR, "JSON生成処理が失敗しました", e);
        } else if (e instanceof MethodArgumentTypeMismatchException) {
            MethodArgumentTypeMismatchException matme = (MethodArgumentTypeMismatchException) e;

            error = new ApiException(VALIDATE_ERROR,
                    "リクエストパラメータが不正です。 パラメータ名:" + matme.getName() + ", 値="
                            + matme.getValue(),
                    e);
        } else {
            error = super.getAppError(e);
        }

        return error;
    }

}
