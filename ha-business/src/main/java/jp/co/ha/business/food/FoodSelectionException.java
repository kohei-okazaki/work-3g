package jp.co.ha.business.food;

import jp.co.ha.common.exception.BaseRuntimeException;
import jp.co.ha.common.exception.CommonErrorCode;

/**
 * 食品の選択を続行できない理由。詳細には検索語や摂取量を含めず、理由の識別子だけを使う。
 *
 * @version 1.0.0
 */
public class FoodSelectionException extends BaseRuntimeException {

    /** 例外の直列化識別子 */
    private static final long serialVersionUID = 1L;

    /**
     * 入力の再確認と食品の再取得を区別する理由。
     *
     * @version 1.0.0
     */
    public enum Reason {
        /** 未取込 */
        NO_MASTER,
        /** 食品情報の変更または廃止 */
        FOOD_CHANGED,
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
        super(CommonErrorCode.VALIDATE_ERROR, reason.name());
        this.reason = reason;
    }

    /**
     * 変換失敗の原因を保持し、入力値を含み得る原因の本文をメッセージに転記しない。
     *
     * @param reason
     *     選択できない理由
     * @param cause
     *     入力の変換に失敗した原因
     */
    public FoodSelectionException(Reason reason, Exception cause) {
        this(reason);
        initCause(cause);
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
