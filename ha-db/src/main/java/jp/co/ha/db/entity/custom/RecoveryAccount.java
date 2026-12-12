package jp.co.ha.db.entity.custom;

/**
 * 回復処理に必要な登録済みアカウントの項目を保持する。
 *
 * @param userId
 *     ユーザID
 * @param encryptedAddress
 *     暗号化された登録アドレス
 * @param version
 *     現在の回復バージョン
 *
 * @version 1.0.0
 */
public record RecoveryAccount(long userId, String encryptedAddress, long version) {
}
