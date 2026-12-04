package jp.co.ha.common.exception;

/**
 * アプリケーションで発生したシステムの例外クラス<br>
 * <ul>
 * <li>DB関連で発生した例外</li>
 * <li>IO関連で発生した例外</li>
 * <li>Session関連で発生した例外</li>
 * <li>AWS関連で発生した例外</li>
 * </ul>
 *
 * @version 1.0.0
 */
public class SystemException extends BaseException {

    /** シリアルバージョンUID */
    private static final long serialVersionUID = 8975593059485986641L;

    /**
     * 原因となった例外を、予期しないエラーとしてシステムの検査例外に変換する。
     *
     * @param e
     *     エラーの原因となった例外
     */
    public SystemException(Exception e) {
        super(e);
    }

    /**
     * エラーコードと詳細メッセージを持つシステムの検査例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param detail
     *     エラーとともに保持する詳細メッセージ
     */
    public SystemException(BaseErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    /**
     * エラーコードと原因となった例外を持つシステムの検査例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param e
     *     エラーの原因となった例外
     */
    public SystemException(BaseErrorCode errorCode, Exception e) {
        super(errorCode, e);
    }

    /**
     * エラーコード、詳細メッセージ、原因となった例外を持つシステムの検査例外を生成する。
     *
     * @param errorCode
     *     エラーの種類を識別するコード
     * @param detail
     *     エラーとともに保持する詳細メッセージ
     * @param e
     *     エラーの原因となった例外
     */
    public SystemException(BaseErrorCode errorCode, String detail, Exception e) {
        super(errorCode, detail, e);
    }

}
