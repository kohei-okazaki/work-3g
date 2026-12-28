package jp.co.ha.api.workout.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.workout.service.WorkoutDeleteApiService;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutDeleteApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutDeleteApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 運動記録削除API<br>
 * 本人の運動記録のうち、指定された1件を論理削除する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkoutDeleteApiController
        extends BaseAppApiController<WorkoutDeleteApiRequest, WorkoutDeleteApiResponse>
        implements WorkoutApiErrors {

    /** 運動記録削除の入出力処理 */
    private final WorkoutDeleteApiService workoutDeleteApiService;

    /**
     * 入力検証と運動記録削除の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param workoutDeleteApiService
     *     運動記録削除の入出力処理
     */
    public WorkoutDeleteApiController(BeanValidator validator,
            WorkoutDeleteApiService workoutDeleteApiService) {
        super(validator);
        this.workoutDeleteApiService = workoutDeleteApiService;
    }

    /**
     * 本人の実績を論理削除する。
     *
     * @param seqUserId
     *     パスで指定された利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @return 運動実績の削除結果
     * @throws BaseException
     *     入力検証または運動操作の利用判定に失敗した場合
     */
    @DeleteMapping("/workouts/{id}")
    public ResponseEntity<WorkoutDeleteApiResponse> delete(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @PathVariable("id") long id) throws BaseException {
        var request = new WorkoutDeleteApiRequest();
        request.setWorkoutId(id);
        super.validate(request, seqUserId, apiKey);

        workoutDeleteApiService.checkRequest(request);

        var response = new WorkoutDeleteApiResponse();
        workoutDeleteApiService.execute(request, response);
        return ok(response);
    }
}
