package jp.co.ha.db.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 実績の明細。筋トレ以外はセットの各列が未設定。
 *
 * @param workoutId
 *     運動実績ID
 * @param date
 *     実施日
 * @param memo
 *     任意のメモ
 * @param exerciseNo
 *     種目の実施順
 * @param exerciseId
 *     運動種目ID
 * @param name
 *     器具を含む種目名
 * @param bodyPart
 *     筋トレの対象部位。他は未指定
 * @param recordType
 *     記録方法
 * @param minutes
 *     種目の所要時間（分）
 * @param distanceKm
 *     移動距離（km）。省略可
 * @param steps
 *     歩数。省略可
 * @param calories
 *     消費カロリー（kcal）。省略可
 * @param calorieSource
 *     消費量の実測・推定区分。消費量なしなら未指定
 * @param setNo
 *     セット番号
 * @param weightKg
 *     使用重量（kg）。自重では未指定
 * @param repetitions
 *     実施回数
 * @param restSeconds
 *     インターバル（秒）。省略可
 * @param updatedAt
 *     同一実績の更新を照合するための更新日時
 * @version 1.0.0
 */
public record WorkoutLine(Long workoutId, LocalDate date, String memo, Integer exerciseNo,
        Long exerciseId, String name, String bodyPart, String recordType, Integer minutes,
        BigDecimal distanceKm, Integer steps, BigDecimal calories, String calorieSource,
        Integer setNo, BigDecimal weightKg, Integer repetitions, Integer restSeconds, LocalDateTime updatedAt) {

    @Override
    public String toString() {
        return "WorkoutLine";
    }
}
