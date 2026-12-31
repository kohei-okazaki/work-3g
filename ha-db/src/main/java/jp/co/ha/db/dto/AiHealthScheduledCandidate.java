package jp.co.ha.db.dto;

/**
 * 定期分析の候補と同一の読取時点で数えた母数を保持する。
 *
 * @param seqUserId
 *     有効な一般利用者のID
 * @param totalCount
 *     起動上限を適用する前の候補人数
 * @version 1.0.0
 */
public record AiHealthScheduledCandidate(long seqUserId, long totalCount) {

    @Override
    public String toString() {
        return "AiHealthScheduledCandidate";
    }
}
