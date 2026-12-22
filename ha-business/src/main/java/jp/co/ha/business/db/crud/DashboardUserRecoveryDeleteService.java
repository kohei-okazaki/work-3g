package jp.co.ha.business.db.crud;

/**
 * 処理済みの回復メール依頼と、期限切れになった回復用データを削除する。
 *
 * @version 1.0.0
 */
public interface DashboardUserRecoveryDeleteService {

    /**
     * 処理が終わった依頼を削除する。
     *
     * @param requestId
     *     削除する回復メール送信依頼ID
     */
    void deleteRequest(long requestId);

    /**
     * 送信開始後に結果が記録されないまま期限切れになった依頼を削除する。
     *
     * @return 削除した行数
     */
    int deleteExpiredSending();

    /**
     * 受付後に期限を過ぎた未送信依頼を少量ずつ削除する。
     */
    void deleteExpiredPending();

    /**
     * 集計時間窓が終わった制限データを少量ずつ削除する。
     */
    void deleteExpiredThrottle();

    /**
     * 有効期限を過ぎた新方式トークンを少量ずつ削除する。
     */
    void deleteExpiredTokens();
}
