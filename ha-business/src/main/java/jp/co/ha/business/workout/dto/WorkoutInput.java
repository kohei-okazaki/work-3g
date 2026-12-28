package jp.co.ha.business.workout.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 画面と一般 API で共通の運動実績入力。
 *
 * @param date
 *     実施日
 * @param memo
 *     任意のメモ
 * @param exercises
 *     実施順の種目一覧
 * @version 1.0.0
 */
public record WorkoutInput(LocalDate date, String memo, List<ExerciseInput> exercises) {

    /**
     * 未入力の行を検証できる状態のまま、実施順と内容を固定する。
     *
     * @param date
     *     実施日
     * @param memo
     *     任意のメモ
     * @param exercises
     *     実施順の種目一覧
     */
    public WorkoutInput {
        exercises = exercises == null ? null : Collections.unmodifiableList(new ArrayList<>(exercises));
    }
}
