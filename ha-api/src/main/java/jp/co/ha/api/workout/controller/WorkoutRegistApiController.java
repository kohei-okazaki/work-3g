package jp.co.ha.api.workout.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.workout.service.WorkoutRegistApiService;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutRegistApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 運動記録登録API<br>
 * 1回の運動で行った種目とセットを実施順にまとめて登録する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkoutRegistApiController
        extends BaseAppApiController<WorkoutRegistApiRequest, WorkoutRegistApiResponse>
        implements WorkoutApiErrors {

    /** 運動記録登録の入出力処理 */
    private final WorkoutRegistApiService workoutRegistApiService;

    /**
     * 入力検証と運動記録登録の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param workoutRegistApiService
     *     運動記録登録の入出力処理
     */
    public WorkoutRegistApiController(BeanValidator validator,
            WorkoutRegistApiService workoutRegistApiService) {
        super(validator);
        this.workoutRegistApiService = workoutRegistApiService;
    }

    /**
     * 全種目を検証して実績を登録する。
     *
     * @param seqUserId
     *     パスで指定された利用者ID
     * @param apiKey
     *     外部APIキー
     * @param body
     *     運動または種目の JSON 本文
     * @return 登録した運動実績ID
     * @throws BaseException
     *     入力検証または運動操作の利用判定に失敗した場合
     */
    @PostMapping(value = "/workouts", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WorkoutRegistApiResponse> register(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestBody byte[] body) throws BaseException {
        var request = new WorkoutRegistApiRequest();
        super.validate(request, seqUserId, apiKey);

        workoutRegistApiService.checkRequest(request);
        workoutRegistApiService.validateInput(request, body);

        var response = new WorkoutRegistApiResponse();
        workoutRegistApiService.execute(request, response);
        return ok(response);
    }
}
