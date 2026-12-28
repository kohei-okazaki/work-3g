package jp.co.ha.business.workout.dto;

/**
 * 保存した実績と再利用可能な入力。
 *
 * @param workoutId
 *     運動実績ID
 * @param workout
 *     実施した運動の内容
 * @version 1.0.0
 */
public record WorkoutRecord(Long workoutId, WorkoutInput workout) {
}
