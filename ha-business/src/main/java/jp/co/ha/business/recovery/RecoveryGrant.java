package jp.co.ha.business.recovery;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * メールリンクの照合後、サーバ側セッションに限定して渡す回復権限。
 *
 * @param seqUserId
 *     照合済みの対象ユーザID
 * @param tokenId
 *     メールリンクと対応する利用者回復トークン情報ID
 * @param version
 *     発行時の回復バージョン
 * @param expiresAt
 *     この権限を利用できる期限（UTC）
 * @version 1.0.0
 */
public record RecoveryGrant(long seqUserId, long tokenId, long version, LocalDateTime expiresAt)
        implements Serializable {
}
