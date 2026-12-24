package jp.co.ha.api.workout.service.impl;

import java.util.Map;
import org.springframework.stereotype.Service;
import jp.co.ha.api.workout.service.WorkoutApiService;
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
public class WorkoutApiServiceImpl implements WorkoutApiService {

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
    WorkoutApiServiceImpl(HealthApiAccessService healthApiAccessService,
            WorkoutService workoutService) {
        this.healthApiAccessService = healthApiAccessService;
        this.workoutService = workoutService;
    }

    @Override
    public String exercises(long userId, String apiKey) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.exercises(userId);
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }

    @Override
    public String addExercise(long userId, String apiKey, byte[] body) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.addExercise(userId, WorkoutJson.read(body, ExerciseInputDefinition.class));
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }

    @Override
    public String register(long userId, String apiKey, byte[] body) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.register(userId, WorkoutJson.read(body, WorkoutInput.class));
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }

    @Override
    public String update(long userId, String apiKey, long id, byte[] body) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        workoutService.update(userId, id, WorkoutJson.read(body, WorkoutInput.class));
        return WorkoutJson.write(Map.of("result", "0"));
    }

    @Override
    public String delete(long userId, String apiKey, long id) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        workoutService.delete(userId, id);
        return WorkoutJson.write(Map.of("result", "0"));
    }

    @Override
    public String history(long userId, String apiKey, Long exerciseId, int page) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.history(userId, exerciseId, page);
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }

    @Override
    public String detail(long userId, String apiKey, long id) throws BaseException {
        healthApiAccessService.checkWorkoutUse(userId, apiKey);
        var data = workoutService.detail(userId, id);
        return WorkoutJson.write(Map.of("result", "0", "data", data));
    }
}
