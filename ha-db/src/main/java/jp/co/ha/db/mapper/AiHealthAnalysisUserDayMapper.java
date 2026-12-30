package jp.co.ha.db.mapper;

import java.time.LocalDate;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.AiHealthAnalysisUserDay;

/**
 * 本人の手動の日次予約・消費回数を管理する。
 *
 * @version 1.0.0
 */
public interface AiHealthAnalysisUserDayMapper {

    /**
     * 初回だけ日次枠を用意し、同時作成済みの回数を引き継ぐ。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param usageDate
     *     利用日
     * @return 処理件数
     */
    int ensure(@Param("seqUserId") long seqUserId, @Param("usageDate") LocalDate usageDate);

    /**
     * 指定した利用日の予約・消費状況を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param usageDate
     *     利用日
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisUserDay find(@Param("seqUserId") long seqUserId, @Param("usageDate") LocalDate usageDate);

    /**
     * 消費済みと予約中の合計が上限に達していない場合だけ一回分を確保する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param usageDate
     *     利用日
     * @param maxCount
     *     回数上限
     * @return 処理件数
     */
    int reserve(@Param("seqUserId") long seqUserId, @Param("usageDate") LocalDate usageDate,
            @Param("maxCount") int maxCount);

    /**
     * 予約を一回分減らし、送信済みの場合だけ消費に振り替える。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param usageDate
     *     利用日
     * @param consumed
     *     送信した場合はtrue
     * @return 処理件数
     */
    int settle(@Param("seqUserId") long seqUserId, @Param("usageDate") LocalDate usageDate,
            @Param("consumed") boolean consumed);

    /**
     * 未精算の予約と参照先を保護し、期限を過ぎた日次枠を削除する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param threshold
     *     削除対象の最終日
     * @return 処理件数
     */
    int deleteExpired(@Param("seqUserId") long seqUserId, @Param("threshold") LocalDate threshold);
}
