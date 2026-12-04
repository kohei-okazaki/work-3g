package jp.co.ha.business.exception;

import jp.co.ha.common.exception.BaseErrorCode;
import jp.co.ha.common.exception.BaseException;

/**
 * 利用条件の不一致や業務処理の失敗を、呼び出し元に伝えるための例外。
 *
 * @version 1.0.0
 */
public class BusinessException extends BaseException {

    /** シリアルバージョンUID */
    private static final long serialVersionUID = -1168840693409783721L;

    /**
     * 原因となった例外で業務処理の失敗を通知する。
     *
     * @param e
     *     業務処理に失敗した原因の例外
     */
    public BusinessException(Exception e) {
        super(e);
    }

    /**
     * エラーコードと詳細を指定して業務処理の失敗を通知する。
     *
     * @param errorCode
     *     エラーコード
     * @param detail
     *     エラーの発生理由を補足するメッセージ
     */
    public BusinessException(BaseErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    /**
     * エラーコードを指定し、元の例外を保持して業務処理の失敗を通知する。
     *
     * @param errorCode
     *     エラーコード
     * @param e
     *     業務処理に失敗した原因の例外
     */
    public BusinessException(BaseErrorCode errorCode, Exception e) {
        super(errorCode, e);
    }

    /**
     * エラーコードと詳細を指定し、元の例外を保持して業務処理の失敗を通知する。
     *
     * @param errorCode
     *     エラーコード
     * @param detail
     *     エラーの発生理由を補足するメッセージ
     * @param e
     *     業務処理に失敗した原因の例外
     */
    public BusinessException(BaseErrorCode errorCode, String detail, Exception e) {
        super(errorCode, detail, e);
    }

}
