package jp.co.ha.common.exception;

/**
 * 実行環境エラーの例外クラス
 *
 * @version 1.0.0
 */
public class SystemRuntimeException extends BaseRuntimeException {

    /** シリアルバージョンUID */
    private static final long serialVersionUID = -8788668488567180289L;

    /**
     * 原因となった例外を、予期しないエラーとしてシステムの実行時例外に変換する。
     *
     * @param e
     *     エラーの原因となった例外
     */
    public SystemRuntimeException(Exception e) {
        super(e);
    }

    /**
     * エラーコードと詳細メッセージを持つシステムの実行時例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param detail
     *     エラーとともに保持する詳細メッセージ
     */
    public SystemRuntimeException(BaseErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    /**
     * エラーコードと原因となった例外を持つシステムの実行時例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param e
     *     エラーの原因となった例外
     */
    public SystemRuntimeException(BaseErrorCode errorCode, Exception e) {
        this(errorCode, "", e);
    }

    /**
     * エラーコード、詳細メッセージ、原因となった例外を持つシステムの実行時例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param detail
     *     エラーとともに保持する詳細メッセージ
     * @param e
     *     エラーの原因となった例外
     */
    public SystemRuntimeException(BaseErrorCode errorCode, String detail, Exception e) {
        super(errorCode, detail, e);
    }

}
