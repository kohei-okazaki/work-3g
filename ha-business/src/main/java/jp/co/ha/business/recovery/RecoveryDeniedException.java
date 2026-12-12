package jp.co.ha.business.recovery;

import java.io.Serial;

/**
 * 回復手続きを継続できないことを、秘密値や拒否理由を含めずに画面処理へ伝える。
 *
 * @version 1.0.0
 */
public class RecoveryDeniedException extends RuntimeException {

    /** 回復拒否例外の直列化バージョン */
    @Serial
    private static final long serialVersionUID = 1L;
}
