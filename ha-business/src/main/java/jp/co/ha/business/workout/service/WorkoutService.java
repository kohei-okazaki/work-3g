package jp.co.ha.business.workout.service;

import java.time.LocalDate;
import java.util.List;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.business.workout.dto.WorkoutRecord;
import jp.co.ha.business.workout.dto.WorkoutPage;
import jp.co.ha.business.workout.dto.WorkoutAnalysis;
import jp.co.ha.db.dto.ExerciseDefinition;

/**
 * Dashboard と一般 API が共用する運動記録と分析の処理。
 *
 * @version 1.0.0
 */
public interface WorkoutService {

    /**
     * 選択可能な種目を返す。
     *
     * @param userId
     *     認証済みの利用者ID
     * @return 共通・本人の種目
     */
    List<ExerciseDefinition> exercises(long userId);

    /**
     * 所有者を固定して独自種目を追加する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param definition
     *     独自種目の入力
     * @return 追加した種目ID
     */
    long addExercise(long userId, ExerciseInputDefinition definition);

    /**
     * 全種目を検証して実績を登録する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param input
     *     入力した実績
     * @return 登録した実績ID
     */
    long register(long userId, WorkoutInput input);

    /**
     * 本人の実績と明細を一括置換する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     * @param input
     *     入力した実績
     */
    void update(long userId, long id, WorkoutInput input);

    /**
     * 本人の実績を論理削除する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     */
    void delete(long userId, long id);

    /**
     * 種目を指定した場合は該当する実績に絞り込む。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @return 本人の履歴と次ページの有無
     */
    WorkoutPage history(long userId, Long exerciseId, int page);

    /**
     * 編集・再利用できる単位で実績を復元する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     * @return 本人の実績
     */
    WorkoutRecord detail(long userId, long id);

    /**
     * 同期間の運動実績と日別最終計測をまとめる。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param from
     *     初日
     * @param to
     *     末日
     * @return 運動と体組成の分析結果
     */
    WorkoutAnalysis analyze(long userId, LocalDate from, LocalDate to);
}
