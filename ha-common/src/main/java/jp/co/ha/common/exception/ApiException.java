package jp.co.ha.common.exception;

/**
 * API例外クラス
 *
 * @version 1.0.0
 */
public class ApiException extends BaseException {

    /** シリアルバージョンUID */
    private static final long serialVersionUID = 2872621907290147159L;

    /**
     * 原因となった例外を、予期しないエラーとしてAPI処理の例外に変換する。
     *
     * @param e
     *     エラーの原因となった例外
     */
    public ApiException(Exception e) {
        super(e);
    }

    /**
     * エラーコードと詳細メッセージを持つAPI処理の例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param detail
     *     エラーとともに保持する詳細メッセージ
     */
    public ApiException(BaseErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    /**
     * エラーコードと原因となった例外を持つAPI処理の例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param e
     *     エラーの原因となった例外
     */
    public ApiException(BaseErrorCode errorCode, Exception e) {
        super(errorCode, e);
    }

    /**
     * エラーコード、詳細メッセージ、原因となった例外を持つAPI処理の例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param detail
     *     エラーとともに保持する詳細メッセージ
     * @param e
     *     エラーの原因となった例外
     */
    public ApiException(BaseErrorCode errorCode, String detail, Exception e) {
        super(errorCode, detail, e);
    }

}
