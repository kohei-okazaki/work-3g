package jp.co.ha.db.mapper;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.RecoveryMailRequest;

/**
 * 回復メール送信依頼の登録・排他取得と状態遷移を行う。
 *
 * @version 1.0.0
 */
public interface UserRecoveryMailRequestMapper {

    /**
     * 有効期限付きの回復メール送信依頼を登録する。
     *
     * @param address
     *     検索用の暗号化済みメールアドレス
     * @param lifetimeSeconds
     *     送信依頼を保持する秒数
     */
    void enqueue(@Param("address") String address, @Param("lifetimeSeconds") long lifetimeSeconds);

    /**
     * 送信を開始できる依頼を1件ロックし、他の処理が保持する行は読み飛ばす。
     *
     * @return 取得できた送信依頼。該当なしの場合はnull
     */
    RecoveryMailRequest lockNextRequest();

    /**
     * 外部送信の直前に送信開始済みの状態と試行回数を記録する。
     *
     * @param requestId
     *     送信を開始する回復メール送信依頼ID
     * @return 更新した行数
     */
    int markSending(@Param("requestId") long requestId);

    /**
     * 明示的な拒否後の再試行を、依頼の期限内で予定する。
     *
     * @param requestId
     *     再試行する回復メール送信依頼ID
     * @param delaySeconds
     *     次に処理できるまでの秒数
     * @return 更新した行数
     */
    int retry(@Param("requestId") long requestId, @Param("delaySeconds") long delaySeconds);

    /**
     * 処理が終わった依頼を削除する。
     *
     * @param requestId
     *     削除する回復メール送信依頼ID
     */
    void deleteRequest(@Param("requestId") long requestId);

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
}
