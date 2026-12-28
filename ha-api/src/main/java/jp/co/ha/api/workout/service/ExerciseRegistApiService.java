package jp.co.ha.api.workout.service;

import org.springframework.stereotype.Service;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.ExerciseRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.ExerciseRegistApiResponse;
import jp.co.ha.business.api.workout.WorkoutJson;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.service.WorkoutService;
import jp.co.ha.common.exception.BaseException;

/**
 * 運動種目登録の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class ExerciseRegistApiService
        implements BaseAppApiService<ExerciseRegistApiRequest, ExerciseRegistApiResponse> {

    /** 利用者と外部APIキーの照合 */
    private final HealthApiAccessService healthApiAccessService;
    /** 運動種目と運動記録の業務処理 */
    private final WorkoutService workoutService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param healthApiAccessService
     *     利用者と外部APIキーの照合
     * @param workoutService
     *     運動種目と運動記録の業務処理
     */
    ExerciseRegistApiService(HealthApiAccessService healthApiAccessService,
            WorkoutService workoutService) {
        this.healthApiAccessService = healthApiAccessService;
        this.workoutService = workoutService;
    }

    @Override
    public void checkRequest(ExerciseRegistApiRequest request) throws BaseException {
        healthApiAccessService.checkWorkoutUse(request.getSeqUserId(), request.getApiKey());
    }

    /**
     * 運動種目登録の入力を認可後に検証する。
     *
     * @param request
     *     運動種目登録の要求
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws WorkoutException
     *     入力形式が不正な場合
     */
    public void validateInput(ExerciseRegistApiRequest request, byte[] body) {
        request.setExercise(WorkoutJson.read(body, ExerciseInputDefinition.class));
    }

    @Override
    public void execute(ExerciseRegistApiRequest request,
            ExerciseRegistApiResponse response) {
        response.setData(workoutService.addExercise(request.getSeqUserId(), request.getExercise()));
    }
}
