package jp.co.ha.db.condition;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 本人の成功履歴を対象終了日の範囲と分析区分で絞り込む。
 *
 * @param seqUserId
 *     一般利用者ID
 * @param stub
 *     スタブ識別
 * @param now
 *     判定日時
 * @param periodType
 *     分析区分。nullは両区分
 * @param startDate
 *     対象終了日の下限。nullは制限なし
 * @param endDate
 *     対象終了日の上限。nullは制限なし
 * @param offset
 *     先頭からの件数
 * @param limit
 *     取得件数の上限
 * @version 1.0.0
 */
public record AiHealthHistoryCondition(long seqUserId, boolean stub, LocalDateTime now, String periodType,
        LocalDate startDate, LocalDate endDate, long offset, int limit) {

    @Override
    public String toString() {
        return "AiHealthHistoryCondition";
    }
}
