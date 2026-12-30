package jp.co.ha.db.condition;

/**
 * 所有者と試行を特定し、再実行前の更新を防ぐ。
 *
 * @param seqUserId
 *     一般利用者ID
 * @param analysisId
 *     分析ID
 * @param attemptNo
 *     試行番号
 * @version 1.0.0
 */
public record AiHealthAttempt(long seqUserId, long analysisId, int attemptNo) {

    @Override
    public String toString() {
        return "AiHealthAttempt";
    }
}
