package jp.co.ha.api.workout.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.workout.service.WorkoutReferenceApiService;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutReferenceApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 運動記録詳細取得API<br>
 * 本人の運動記録を1件取得し、実施した種目と各セットの詳細を返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkoutReferenceApiController
        extends BaseAppApiController<WorkoutReferenceApiRequest, WorkoutReferenceApiResponse>
        implements WorkoutApiErrors {

    /** 運動記録照会の入出力処理 */
    private final WorkoutReferenceApiService workoutReferenceApiService;

    /**
     * 入力検証と運動記録照会の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param workoutReferenceApiService
     *     運動記録照会の入出力処理
     */
    public WorkoutReferenceApiController(BeanValidator validator,
            WorkoutReferenceApiService workoutReferenceApiService) {
        super(validator);
        this.workoutReferenceApiService = workoutReferenceApiService;
    }

    /**
     * 編集・再利用できる単位で実績を復元する。
     *
     * @param seqUserId
     *     パスで指定された利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @return 本人の運動実績と明細
     * @throws BaseException
     *     入力検証または運動操作の利用判定に失敗した場合
     */
    @GetMapping("/workouts/{id}")
    public ResponseEntity<WorkoutReferenceApiResponse> detail(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @PathVariable("id") long id) throws BaseException {
        var request = new WorkoutReferenceApiRequest();
        request.setWorkoutId(id);
        super.validate(request, seqUserId, apiKey);

        workoutReferenceApiService.checkRequest(request);

        var response = new WorkoutReferenceApiResponse();
        workoutReferenceApiService.execute(request, response);
        return ok(response);
    }
}
