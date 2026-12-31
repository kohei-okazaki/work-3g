package jp.co.ha.db.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.entity.AiHealthAnalysisSlot;

/**
 * 実通信の同時実行枠を試行と取得世代で管理する。
 *
 * @version 1.0.0
 */
public interface AiHealthAnalysisSlotMapper {

    /**
     * 利用明細への書き込みに先立ち、共通の枠をロックする。
     *
     * @param slotNo
     *     枠番号
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisSlot lock(@Param("slotNo") int slotNo);

    /**
     * 空きまたは期限切れの枠を本人の未送信試行に割り当てる。
     *
     * @param slotNo
     *     枠番号
     * @param generation
     *     取得世代
     * @param attempt
     *     所有者と試行
     * @param now
     *     判定日時
     * @param leaseUntil
     *     占有期限
     * @return 処理件数
     */
    int acquire(@Param("slotNo") int slotNo, @Param("generation") long generation,
            @Param("attempt") AiHealthAttempt attempt, @Param("now") LocalDateTime now,
            @Param("leaseUntil") LocalDateTime leaseUntil);

    /**
     * 終了済みまたは占有期限切れの同じ試行・世代だけを解放する。
     *
     * @param slotNo
     *     枠番号
     * @param generation
     *     取得世代
     * @param attempt
     *     所有者と試行
     * @param now
     *     判定日時
     * @return 処理件数
     */
    int release(@Param("slotNo") int slotNo, @Param("generation") long generation,
            @Param("attempt") AiHealthAttempt attempt, @Param("now") LocalDateTime now);

    /**
     * 結果不明の通信のうち安全期限に達した通信枠だけを回収する。
     *
     * @param now
     *     判定日時
     * @return 回収件数
     */
    int releaseExpired(@Param("now") LocalDateTime now);
}
