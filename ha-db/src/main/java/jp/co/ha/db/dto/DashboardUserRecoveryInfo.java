package jp.co.ha.db.dto;

import jp.co.ha.common.log.annotation.Mask;

/**
 * 回復処理に必要な登録済み一般利用者の項目を保持する。
 *
 * @param seqUserId
 *     ユーザID
 * @param encryptedAddress
 *     暗号化済みの登録メールアドレス
 * @param version
 *     パスワード再設定の世代
 * @version 1.0.0
 */
public record DashboardUserRecoveryInfo(long seqUserId, @Mask String encryptedAddress, long version) {

    /** ログに項目の値が展開されるのを防ぐ。 */
    @Override
    public String toString() {
        return "DashboardUserRecoveryInfo[****]";
    }
}
