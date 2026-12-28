package jp.co.ha.business.workout;

/**
 * 利用者に伝えられる固定文言だけを持つ運動入力・所有者のエラー。
 *
 * @version 1.0.0
 */
public class WorkoutException extends RuntimeException {

    /** 直列化の互換性識別子 */
    private static final long serialVersionUID = 1L;

    /**
     * 入力値を含まないエラーを生成する。
     *
     * @param message
     *     画面用の案内
     */
    public WorkoutException(String message) {
        super(message);
    }
}
