package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthReservation;
import jp.co.ha.db.condition.AiHealthSettlement;
import jp.co.ha.db.dto.AiHealthUsageSummary;
import jp.co.ha.db.entity.AiHealthAnalysisUsage;

/**
 * 試行ごとの実通信の予約・送信許可・保留・精算と明細の参照を担う。
 *
 * @version 1.0.0
 */
public interface AiHealthAnalysisUsageMapper {

    /**
     * 本人の現行試行に受付時点の料金を記録する。スタブの料金明細は作成しない。
     *
     * @param attempt
     *     所有者と試行
     * @param reservation
     *     予約する利用枠
     * @return 処理件数
     */
    int reserve(@Param("attempt") AiHealthAttempt attempt,
            @Param("reservation") AiHealthReservation reservation);

    /**
     * 本人の試行の料金・利用日を取得する。再実行前の明細も試行番号で識別する。
     *
     * @param attempt
     *     所有者と試行
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisUsage find(AiHealthAttempt attempt);

    /**
     * 当日の有効な予約に対し送信を一度だけ許可し、同じ世代の枠を通信終了予定まで延長する。
     *
     * @param attempt
     *     所有者と試行
     * @param consentVersion
     *     同意文面版
     * @param slotNo
     *     枠番号
     * @param generation
     *     取得世代
     * @param now
     *     判定日時
     * @param leaseUntil
     *     占有期限
     * @return 試行と枠を同時に更新できた場合はtrue
     */
    boolean authorize(@Param("attempt") AiHealthAttempt attempt, @Param("consentVersion") String consentVersion,
            @Param("slotNo") int slotNo, @Param("generation") long generation, @Param("now") LocalDateTime now,
            @Param("leaseUntil") LocalDateTime leaseUntil);

    /**
     * 送信後の不明分は最大予約額を保持し、判明した要求IDを照合用に残す。
     *
     * @param attempt
     *     所有者と試行
     * @param requestId
     *     照合用要求ID
     * @param outcome
     *     実行結果区分
     * @return 処理件数
     */
    int hold(@Param("attempt") AiHealthAttempt attempt, @Param("requestId") String requestId,
            @Param("outcome") String outcome);

    /**
     * 送信確定または照合待ちの試行に限り利用量と精算額を一度だけ記録する。
     *
     * @param attempt
     *     所有者と試行
     * @param settlement
     *     確定した利用量と料金
     * @return 処理件数
     */
    int settle(@Param("attempt") AiHealthAttempt attempt, @Param("settlement") AiHealthSettlement settlement);

    /**
     * 未送信の場合だけ試行を取り消す。
     *
     * @param attempt
     *     所有者と試行
     * @param outcome
     *     実行結果区分
     * @return 処理件数
     */
    int release(@Param("attempt") AiHealthAttempt attempt, @Param("outcome") String outcome);

    /**
     * 指定した利用日の範囲で、本人の予約中と消費済みの明細を集計する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param startDate
     *     対象開始日
     * @param endDate
     *     対象終了日
     * @return 該当行。該当なしはnull
     */
    AiHealthUsageSummary summarizeUser(@Param("seqUserId") long seqUserId,
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /**
     * 指定した利用日の範囲で全体の明細を集計する。削除後の予算判定には月次枠を使う。
     *
     * @param startDate
     *     対象開始日
     * @param endDate
     *     対象終了日
     * @return 該当行。該当なしはnull
     */
    AiHealthUsageSummary summarizeSystem(@Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    /**
     * 期限切れまたは退会済みの確定明細を実行枠解放後に削除する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param threshold
     *     削除対象の最終日
     * @return 処理件数
     */
    int deleteExpired(@Param("seqUserId") long seqUserId, @Param("threshold") LocalDate threshold);
}
