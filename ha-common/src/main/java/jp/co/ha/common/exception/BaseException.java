package jp.co.ha.common.exception;

/**
 * アプリ内で扱う基底例外クラス
 *
 * @version 1.0.0
 */
public abstract class BaseException extends Exception implements BaseAppError {

    /** シリアルバージョンUID */
    private static final long serialVersionUID = -5399990606605542371L;

    /** ログ出力やアプリケーションのエラー応答で参照するエラーコード。 */
    private BaseErrorCode errorCode;
    /** エラーに関する追加情報を保持するメッセージ。 */
    private String detail;

    /**
     * 原因となった例外を、予期しないエラーとしてアプリケーションの検査例外に変換する。
     *
     * @param e
     *     エラーの原因となった例外
     */
    public BaseException(Exception e) {
        this(CommonErrorCode.UNEXPECTED_ERROR, e);
    }

    /**
     * エラーコードと詳細メッセージを持つアプリケーションの検査例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param detail
     *     エラーとともに保持する詳細メッセージ
     */
    public BaseException(BaseErrorCode errorCode, String detail) {
        this.errorCode = errorCode;
        this.detail = detail;
    }

    /**
     * エラーコードと原因となった例外を持つアプリケーションの検査例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param e
     *     エラーの原因となった例外
     */
    public BaseException(BaseErrorCode errorCode, Exception e) {
        this(errorCode, "", e);
    }

    /**
     * エラーコード、詳細メッセージ、原因となった例外を持つアプリケーションの検査例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param detail
     *     エラーとともに保持する詳細メッセージ
     * @param e
     *     エラーの原因となった例外
     */
    public BaseException(BaseErrorCode errorCode, String detail, Exception e) {
        super(e);
        this.errorCode = errorCode;
        this.detail = detail;
    }

    @Override
    public BaseErrorCode getErrorCode() {
        return errorCode;
    }

    @Override
    public String getDetail() {
        return detail;
    }

}
