package jp.co.ha.db.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.AiHealthScheduledCandidate;
import jp.co.ha.db.entity.AiHealthAnalysisConsent;

/**
 * 同意と定期設定を所有者・世代別に管理し、定期分析の候補者を取得する。
 *
 * @version 1.0.0
 */
public interface AiHealthAnalysisConsentMapper {

    /**
     * 有効な本人の設定を取得する。未登録は未同意として扱う。
     *
     * @param seqUserId
     *     一般利用者ID
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisConsent find(@Param("seqUserId") long seqUserId);

    /**
     * 本人をロックした後に同意の最新世代をロックする。
     *
     * @param seqUserId
     *     一般利用者ID
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisConsent lock(@Param("seqUserId") long seqUserId);

    /**
     * 本人の初回同意を定期無効で登録する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param consentVersion
     *     同意文面版
     * @param now
     *     判定日時
     * @return 処理件数
     */
    int insert(@Param("seqUserId") long seqUserId, @Param("consentVersion") String consentVersion,
            @Param("now") LocalDateTime now);

    /**
     * 再同意時に旧世代を失効させ、定期設定を解除する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param consentGeneration
     *     同意世代
     * @param consentVersion
     *     同意文面版
     * @param now
     *     判定日時
     * @return 処理件数
     */
    int renew(@Param("seqUserId") long seqUserId, @Param("consentGeneration") long consentGeneration,
            @Param("consentVersion") String consentVersion, @Param("now") LocalDateTime now);

    /**
     * 停止・退会時に本人の同意と定期設定を失効させる。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param consentGeneration
     *     同意世代
     * @param now
     *     判定日時
     * @return 処理件数
     */
    int stop(@Param("seqUserId") long seqUserId, @Param("consentGeneration") long consentGeneration,
            @Param("now") LocalDateTime now);

    /**
     * 有効な同意と設定の両世代が一致する場合だけ定期設定を変更する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param consentGeneration
     *     同意世代
     * @param scheduleGeneration
     *     定期設定世代
     * @param enabled
     *     定期分析の有効設定
     * @return 処理件数
     */
    int changeSchedule(@Param("seqUserId") long seqUserId, @Param("consentGeneration") long consentGeneration,
            @Param("scheduleGeneration") long scheduleGeneration, @Param("enabled") boolean enabled);

    /**
     * 現行版で定期に同意し、対象期間に有効な健康記録を持つ本人を未処理優先で取得する。
     *
     * @param consentVersion
     *     同意文面版
     * @param from
     *     期間の開始日時（含む）
     * @param until
     *     期間の終了日時（含まない）
     * @param periodType
     *     分析区分
     * @param limit
     *     取得件数の上限
     * @return 上限適用前の候補人数を含む処理対象一覧
     */
    List<AiHealthScheduledCandidate> findScheduled(@Param("consentVersion") String consentVersion,
            @Param("from") LocalDateTime from, @Param("until") LocalDateTime until,
            @Param("periodType") String periodType, @Param("limit") int limit);

    /**
     * 利用停止済みで退会済みの所有者の同意だけを削除する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @return 処理件数
     */
    int deleteWithdrawn(@Param("seqUserId") long seqUserId);
}
