package jp.co.ha.business.workout;

import jp.co.ha.common.exception.BaseRuntimeException;
import jp.co.ha.common.exception.CommonErrorCode;

/**
 * 運動入力・所有者のエラー。画面に渡すメッセージには入力値や原因の本文を含めない。
 *
 * @version 1.0.0
 */
public class WorkoutException extends BaseRuntimeException {

    /** 直列化の互換性識別子 */
    private static final long serialVersionUID = 1L;

    /**
     * 入力値を含まないエラーを生成する。
     *
     * @param message
     *     画面用の案内
     */
    public WorkoutException(String message) {
        this(message, null);
    }

    /**
     * 変換や保存の失敗原因と、画面に表示できる案内を分けて保持する。
     *
     * @param message
     *     入力値を含まない固定の案内
     * @param cause
     *     変換または保存の失敗原因。入力検証だけの場合はnull
     */
    public WorkoutException(String message, Exception cause) {
        super(CommonErrorCode.VALIDATE_ERROR, message, cause);
    }

    @Override
    public String getMessage() {
        return getDetail();
    }
}
