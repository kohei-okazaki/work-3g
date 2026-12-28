package jp.co.ha.db.dto;

import java.time.LocalDate;

/**
 * 運動履歴の実績単位の見出し。
 *
 * @param workoutId
 *     運動実績ID
 * @param date
 *     実施日
 * @param names
 *     実施順の種目名
 * @param minutes
 *     種目の所要時間（分）
 * @version 1.0.0
 */
public record WorkoutSummary(Long workoutId, LocalDate date, String names, Integer minutes) {
}
