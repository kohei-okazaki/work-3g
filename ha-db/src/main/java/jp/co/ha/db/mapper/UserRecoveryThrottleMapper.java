package jp.co.ha.db.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

/**
 * 回復操作の時間枠別試行回数を管理する。
 *
 * @version 1.0.0
 */
public interface UserRecoveryThrottleMapper {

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
