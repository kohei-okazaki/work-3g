package jp.co.ha.api.workout.service;

import java.util.Map;
import org.springframework.stereotype.Service;
import jp.co.ha.business.api.workout.WorkoutJson;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.business.workout.service.WorkoutService;
import jp.co.ha.common.exception.BaseException;

/**
 * 運動操作の許可を確認し、認証済みの利用者として共通業務処理を呼ぶ。
 *
 * @version 1.0.0
 */
@Service
public class WorkoutApiService {

    /** 所有者と外部キーの照合 */
    private final HealthApiAccessService healthApiAccessService;
    /** 共通の運動記録 */
    private final WorkoutService workoutService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param healthApiAccessService
     *     所有者と外部キーの照合
     * @param workoutService
     *     共通の運動記録
     */
    WorkoutApiService(HealthApiAccessService healthApiAccessService,
            WorkoutService workoutService) {
        this.healthApiAccessService = healthApiAccessService;
        this.workoutService = workoutService;
    }

    /**
     * 選択可能な種目を返す。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    public String exercises(long userId, String apiKey) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.exercises(userId);
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }

    /**
     * 所有者を固定して独自種目を追加する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    public String addExercise(long userId, String apiKey, byte[] body) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.addExercise(userId, WorkoutJson.read(body, ExerciseInputDefinition.class));
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }

    /**
     * 全種目を検証して実績を登録する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    public String register(long userId, String apiKey, byte[] body) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.register(userId, WorkoutJson.read(body, WorkoutInput.class));
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }

    /**
     * 本人の実績と明細を一括置換する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    public String update(long userId, String apiKey, long id, byte[] body) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        workoutService.update(userId, id, WorkoutJson.read(body, WorkoutInput.class));
        return WorkoutJson.write(Map.of("result", "0"));
    }

    /**
     * 本人の実績を論理削除する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    public String delete(long userId, String apiKey, long id) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        workoutService.delete(userId, id);
        return WorkoutJson.write(Map.of("result", "0"));
    }

    /**
     * 種目を指定した場合は該当する実績に絞り込む。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    public String history(long userId, String apiKey, Long exerciseId, int page) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.history(userId, exerciseId, page);
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }

    /**
     * 編集・再利用できる単位で実績を復元する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    public String detail(long userId, String apiKey, long id) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.detail(userId, id);
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }
}
