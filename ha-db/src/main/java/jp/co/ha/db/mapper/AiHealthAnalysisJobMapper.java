package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.AiHealthAnalysisJob;

/**
 * 分析区分と基準日ごとに定期処理の所有権と進捗を管理する。
 *
 * @version 1.0.0
 */
public interface AiHealthAnalysisJobMapper {

    /**
     * 最初の定期実行を取得する。同じ分析区分・基準日の二重起動は主キーで拒否する。
     *
     * @param periodType
     *     分析区分
     * @param baseDate
     *     定期基準日
     * @param runId
     *     実行ID
     * @param leaseUntil
     *     占有期限
     * @return 処理件数
     */
    int insert(@Param("periodType") String periodType, @Param("baseDate") LocalDate baseDate,
            @Param("runId") String runId, @Param("leaseUntil") LocalDateTime leaseUntil);

    /**
     * 再開時の判断に使う実行世代・期限・進捗をロックする。
     *
     * @param periodType
     *     分析区分
     * @param baseDate
     *     定期基準日
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisJob lock(@Param("periodType") String periodType, @Param("baseDate") LocalDate baseDate);

    /**
     * 終了済みまたは期限切れの所有権を新世代に切り替え、今回の処理件数をゼロにする。
     *
     * @param periodType
     *     分析区分
     * @param baseDate
     *     定期基準日
     * @param runId
     *     実行ID
     * @param generation
     *     取得世代
     * @param now
     *     判定日時
     * @param leaseUntil
     *     占有期限
     * @return 処理件数
     */
    int resume(@Param("periodType") String periodType, @Param("baseDate") LocalDate baseDate,
            @Param("runId") String runId, @Param("generation") long generation, @Param("now") LocalDateTime now,
            @Param("leaseUntil") LocalDateTime leaseUntil);

    /**
     * 実行を所有する世代だけが今回の処理件数を上限まで一件ずつ確保する。
     *
     * @param job
     *     定期実行のキーと取得世代
     * @param now
     *     判定日時
     * @param limit
     *     1起動の上限
     * @return 処理件数
     */
    int claim(@Param("job") AiHealthAnalysisJob job, @Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * 日替わり等で未送信の予約を取り直すとき、同じ実行の処理枠だけを戻す。
     *
     * @param job
     *     定期実行のキーと取得世代
     * @param now
     *     判定日時
     * @return 更新件数
     */
    int releaseClaim(@Param("job") AiHealthAnalysisJob job, @Param("now") LocalDateTime now);

    /**
     * 期限内の所有者だけが進捗を更新し、期限を延長または終了できる。
     *
     * @param job
     *     現在の所有者・世代と更新後の進捗
     * @param now
     *     判定日時
     * @return 処理件数
     */
    int saveProgress(@Param("job") AiHealthAnalysisJob job, @Param("now") LocalDateTime now);

    /**
     * 利用明細からの参照がなく終了した古い定期実行だけを削除する。
     *
     * @param threshold
     *     削除対象の最終日
     * @return 処理件数
     */
    int deleteExpired(@Param("threshold") LocalDate threshold);
}
