package jp.co.ha.business.workout.dto;

import java.math.BigDecimal;

/**
 * 種目名を含まない期間内の運動量。外部重量のないときは重量と負荷量を空にする。
 *
 * @param sessions
 *     運動回数
 * @param minutes
 *     運動時間（分）
 * @param strengthSessions
 *     筋トレを含む運動回数
 * @param sets
 *     セット数
 * @param repetitions
 *     自重も含む反復回数
 * @param maxWeightKg
 *     最大外部重量（kg）。比較できない場合もnull
 * @param volumeKgReps
 *     外部重量と回数の積の合計（kg・回）。比較できない場合もnull
 * @version 1.0.0
 */
public record WorkoutTotals(long sessions, long minutes, long strengthSessions, long sets, long repetitions,
        BigDecimal maxWeightKg, BigDecimal volumeKgReps) {

    @Override
    public String toString() {
        return "WorkoutTotals";
    }
}
