package jp.co.ha.common.exception;

import java.util.Locale;

import org.springframework.context.MessageSource;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * Exceptionハンドラー基底インターフェース
 *
 * @version 1.0.0
 */
public abstract class BaseExceptionHandler {

    /** 例外の種別に応じたレベルで障害を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(BaseExceptionHandler.class);
    /** エラーコードに対応する応答メッセージを解決するメッセージソース。 */
    protected final MessageSource messageSource;

    /**
     * エラーコードから応答メッセージを解決するための依存関係を初期化する。
     *
     * @param messageSource
     *     エラーコードに対応する応答メッセージを解決するメッセージソース。
     */
    protected BaseExceptionHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /**
     * アプリ例外を返す
     *
     * @param e
     *     例外
     * @return アプリ例外
     */
    protected BaseAppError getAppError(Exception e) {

        BaseAppError error = null;
        if (e instanceof BaseAppError) {
            error = (BaseAppError) e;
        } else {
            BaseErrorCode errorCode = CommonErrorCode.UNEXPECTED_ERROR;
            String detail = messageSource.getMessage(errorCode.getOuterErrorCode(), null,
                    Locale.getDefault());
            error = new SystemException(errorCode, detail, e);
        }

        return error;
    }

    /**
     * 指定したエラーメッセージのログを出力する
     *
     * @param errorMessage
     *     エラーメッセージ
     * @param e
     *     例外クラス
     */
    protected void outLog(String errorMessage, Exception e) {

        if (e instanceof BaseException) {
            BaseException be = (BaseException) e;
            switch (be.getErrorCode().getLogLevel()) {
            case ERROR:
                logger.error(errorMessage, be);
                break;
            case WARN:
                logger.warn(errorMessage, be);
                break;
            default:
                break;
            }
        } else {
            // Dashboard の通知では非検査例外も従来どおり ERROR で記録する。
            logger.error(errorMessage, e);
        }

    }

    /**
     * ログエラーメッセージを返す
     *
     * @param e
     *     例外クラス
     * @return ログエラーメッセージ
     */
    protected String getLogErrorMessage(Exception e) {
        BaseAppError error = this.getAppError(e);
        return new StringBuilder()
                .append("(")
                .append(error.getErrorCode().getOuterErrorCode())
                .append(")")
                .append(error.getDetail())
                .toString();
    }
}
