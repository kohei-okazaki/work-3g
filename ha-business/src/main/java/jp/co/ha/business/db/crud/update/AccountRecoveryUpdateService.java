package jp.co.ha.business.db.crud.update;

/**
 * 回復処理のパスワード、トークンの利用状態と送信依頼の進行状態を更新する。
 *
 * @version 1.0.0
 */
public interface AccountRecoveryUpdateService {

    /**
     * 回復バージョンが変わっていない対象のパスワードを更新する。
     *
     * @param userId
     *     対象ユーザID
     * @param version
     *     更新直前の回復バージョン
     * @param passwordHash
     *     確認済みの保存用ハッシュ
     * @return 更新した行数
     */
    int resetPassword(long userId, long version, String passwordHash);

    /**
     * 対象が一致する有効な未消費トークンに消費日時を設定する。
     *
     * @param tokenId
     *     更新対象のトークン行ID
     * @param userId
     *     更新対象のユーザID
     * @return 更新した行数
     */
    int consumeToken(long tokenId, long userId);

    /**
     * 送信が明示的に拒否されたメールのトークンを失効させる。
     *
     * @param digest
     *     送信依頼で発行したトークンのダイジェスト
     */
    void revokeUnsentToken(byte[] digest);

    /**
     * 外部送信の直前に送信開始済みの状態と試行回数を記録する。
     *
     * @param requestId
     *     送信を開始する依頼ID
     * @return 更新した行数
     */
    int markSending(long requestId);

    /**
     * 明示的な拒否後の再試行を、依頼の期限内で予定する。
     *
     * @param requestId
     *     再試行する依頼ID
     * @param delaySeconds
     *     次に処理できるまでの秒数
     * @return 更新した行数
     */
    int retry(long requestId, long delaySeconds);
}
