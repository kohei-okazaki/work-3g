package jp.co.ha.business.food;

/**
 * 食品の選択を続行できない理由。検索語や摂取量を例外に保持しない。
 *
 * @version 1.0.0
 */
public class FoodSelectionException extends RuntimeException {

    /** 例外の直列化識別子 */
    private static final long serialVersionUID = 1L;

    /**
     * 入力の再確認と版の再取得を区別する理由。
     *
     * @version 1.0.0
     */
    public enum Reason {
        /** 未取込 */
        NOT_PUBLISHED,
        /** 公開版の切替 */
        VERSION_CHANGED,
        /** 本人による別の操作で食事の更新世代が進んだ */
        STALE_MEAL,
        /** 入力不正または食品なし */
        INVALID
    }

    /** 再選択の要否 */
    private final Reason reason;

    /**
     * 選択できない理由を保持する。
     *
     * @param reason
     *     理由
     */
    public FoodSelectionException(Reason reason) {
        this.reason = reason;
    }

    /**
     * 画面と API で共通の理由を返す。
     *
     * @return 理由
     */
    public Reason reason() {
        return reason;
    }
}
