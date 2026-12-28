package jp.co.ha.db.dto;

import java.time.LocalDateTime;

import jp.co.ha.common.log.annotation.Mask;

/**
 * 有効性の照合に必要な回復トークン行の情報を保持する。
 *
 * @param tokenId
 *     利用者回復トークン情報ID
 * @param seqUserId
 *     トークンの対象ユーザID
 * @param issuedVersion
 *     発行時の回復バージョン
 * @param addressFingerprint
 *     発行時の登録アドレスの識別値
 * @param expiresAt
 *     トークン有効期限（UTC）
 * @version 1.0.0
 */
public record RecoveryToken(long tokenId, long seqUserId, long issuedVersion,
        @Mask String addressFingerprint, LocalDateTime expiresAt) {

    /** ログに項目の値が展開されるのを防ぐ。 */
    @Override
    public String toString() {
        return "RecoveryToken[****]";
    }
}
