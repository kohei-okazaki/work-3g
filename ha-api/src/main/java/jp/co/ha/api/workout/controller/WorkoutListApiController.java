package jp.co.ha.api.workout.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.workout.service.WorkoutListApiService;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutListApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 運動記録一覧取得API<br>
 * 本人の運動記録をページ単位で返す。種目が指定された場合は、その種目を含む記録に絞り込む。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkoutListApiController
        extends BaseAppApiController<WorkoutListApiRequest, WorkoutListApiResponse>
        implements WorkoutApiErrors {

    /** 運動記録一覧取得の入出力処理 */
    private final WorkoutListApiService workoutListApiService;

    /**
     * 入力検証と運動記録一覧取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param workoutListApiService
     *     運動記録一覧取得の入出力処理
     */
    public WorkoutListApiController(BeanValidator validator,
            WorkoutListApiService workoutListApiService) {
        super(validator);
        this.workoutListApiService = workoutListApiService;
    }

    /**
     * 種目を指定した場合は該当する実績に絞り込む。
     *
     * @param seqUserId
     *     パスで指定された利用者ID
     * @param apiKey
     *     外部APIキー
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @return 本人の運動実績の一覧
     * @throws BaseException
     *     入力検証または運動操作の利用判定に失敗した場合
     */
    @GetMapping("/workouts")
    public ResponseEntity<WorkoutListApiResponse> history(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam(name = "exercise_id", required = false) Long exerciseId,
            @RequestParam(name = "page", defaultValue = "0") int page) throws BaseException {
        var request = new WorkoutListApiRequest();
        request.setExerciseId(exerciseId);
        request.setPage(page);
        super.validate(request, seqUserId, apiKey);

        workoutListApiService.checkRequest(request);

        var response = new WorkoutListApiResponse();
        workoutListApiService.execute(request, response);
        return ok(response);
    }
}
