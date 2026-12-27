package jp.co.ha.api.workout.service;

import org.springframework.stereotype.Service;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.ExerciseListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.ExerciseListApiResponse;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.workout.service.WorkoutService;
import jp.co.ha.common.exception.BaseException;

/**
 * 運動種目一覧取得の利用可否を確認し、処理結果を応答にまとめる。
 *
 * @version 1.0.0
 */
@Service
public class ExerciseListApiService
        implements BaseAppApiService<ExerciseListApiRequest, ExerciseListApiResponse> {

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
    ExerciseListApiService(HealthApiAccessService healthApiAccessService,
            WorkoutService workoutService) {
        this.healthApiAccessService = healthApiAccessService;
        this.workoutService = workoutService;
    }

    @Override
    public void checkRequest(ExerciseListApiRequest request) throws BaseException {
        healthApiAccessService.checkWorkoutUse(request.getSeqUserId(), request.getApiKey());
    }

    @Override
    public void execute(ExerciseListApiRequest request,
            ExerciseListApiResponse response) {
        response.setData(workoutService.exercises(request.getSeqUserId()));
    }
}
