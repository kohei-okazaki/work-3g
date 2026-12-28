package jp.co.ha.api.workout.service;

import org.springframework.stereotype.Service;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutUpdateApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutUpdateApiResponse;
import jp.co.ha.business.api.workout.WorkoutJson;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.business.workout.service.WorkoutService;
import jp.co.ha.common.exception.BaseException;

/**
 * 運動記録更新の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class WorkoutUpdateApiService
        implements BaseAppApiService<WorkoutUpdateApiRequest, WorkoutUpdateApiResponse> {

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
    WorkoutUpdateApiService(HealthApiAccessService healthApiAccessService,
            WorkoutService workoutService) {
        this.healthApiAccessService = healthApiAccessService;
        this.workoutService = workoutService;
    }

    @Override
    public void checkRequest(WorkoutUpdateApiRequest request) throws BaseException {
        healthApiAccessService.checkWorkoutUse(request.getSeqUserId(), request.getApiKey());
    }

    /**
     * 運動記録更新の入力を認可後に検証する。
     *
     * @param request
     *     運動記録更新の要求
     * @param body
     *     受信した本文。未指定の場合はnull
     * @throws WorkoutException
     *     入力形式が不正な場合
     */
    public void validateInput(WorkoutUpdateApiRequest request, byte[] body) {
        request.setWorkout(WorkoutJson.read(body, WorkoutInput.class));
    }

    @Override
    public void execute(WorkoutUpdateApiRequest request,
            WorkoutUpdateApiResponse response) {
        workoutService.update(request.getSeqUserId(), request.getWorkoutId(), request.getWorkout());
        response.setResultType(ResultType.SUCCESS);
    }
}
