package jp.co.ha.business.recovery;

import java.io.Serial;

import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.common.exception.BaseRuntimeException;

/**
 * 回復手続きを継続できないことを、秘密値や拒否理由を含めずに画面処理へ伝える。
 *
 * @version 1.0.0
 */
public class RecoveryDeniedException extends BaseRuntimeException {

    /** 回復拒否例外の直列化バージョン */
    @Serial
    private static final long serialVersionUID = 1L;

    /** 回復状態や照合結果にかかわらず同じ拒否を通知する。 */
    public RecoveryDeniedException() {
        super(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, "再設定を続けられません。");
    }
}
