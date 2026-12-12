package jp.co.ha.db.mapper.custom;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.custom.RecoveryMailRequest;

/**
 * ダッシュボードのタスク間で共有する回復メールの送信依頼と発行制限を管理する。
 *
 * @version 1.0.0
 */
public interface RecoveryMailMapper {

    /**
     * 有効期限付きの回復メール送信依頼を登録する。
     *
     * @param address
     *     暗号化された検索用アドレス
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
     *     送信を開始する依頼ID
     * @return 更新した行数
     */
    int markSending(@Param("requestId") long requestId);

    /**
     * 明示的な拒否後の再試行を、依頼の期限内で予定する。
     *
     * @param requestId
     *     再試行する依頼ID
     * @param delaySeconds
     *     次に処理できるまでの秒数
     * @return 更新した行数
     */
    int retry(@Param("requestId") long requestId, @Param("delaySeconds") long delaySeconds);

    /**
     * 処理が終わった依頼を削除する。
     *
     * @param requestId
     *     削除する送信依頼ID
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

    /**
     * 時間窓の試行回数を原子的に加算し、上限を超えたことが分かる値で打ち止めにする。
     *
     * @param action
     *     制限する操作
     * @param key
     *     対象の識別値
     * @param window
     *     集計開始時刻
     * @param expires
     *     集計期限
     * @param ceiling
     *     保存する試行回数の上限
     */
    void countAttempt(@Param("action") String action, @Param("key") byte[] key,
            @Param("window") LocalDateTime window, @Param("expires") LocalDateTime expires,
            @Param("ceiling") int ceiling);

    /**
     * 加算と同じトランザクションで現在の試行回数を取得する。
     *
     * @param action
     *     制限する操作
     * @param key
     *     対象の識別値
     * @param window
     *     集計開始時刻
     * @return 現在の試行回数
     */
    int getAttempts(@Param("action") String action, @Param("key") byte[] key,
            @Param("window") LocalDateTime window);

    /**
     * 集計時間窓が終わった制限データを少量ずつ削除する。
     */
    void deleteExpiredThrottle();
}
