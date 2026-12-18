package jp.co.ha.db.dto;

import jp.co.ha.common.log.annotation.Mask;

/**
 * 送信処理がトランザクション内で取得した依頼を表す。
 *
 * @param requestId
 *     送信依頼ID
 * @param encryptedAddress
 *     暗号化された検索用アドレス
 * @param attempts
 *     すでに開始した送信の回数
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
