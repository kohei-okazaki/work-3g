package jp.co.ha.db.dto;

import jp.co.ha.common.log.annotation.Mask;

/**
 * 送信処理がトランザクション内で取得した依頼を表す。
 *
 * @param requestId
 *     回復メール送信依頼ID
 * @param encryptedAddress
 *     検索用の暗号化済みメールアドレス
 * @param attempts
 *     送信を開始した回数
 *
 * @version 1.0.0
 */
public record RecoveryMailRequest(long requestId, @Mask String encryptedAddress, int attempts) {

    /** ログに項目の値が展開されるのを防ぐ。 */
    @Override
    public String toString() {
        return "RecoveryMailRequest[****]";
    }
}
