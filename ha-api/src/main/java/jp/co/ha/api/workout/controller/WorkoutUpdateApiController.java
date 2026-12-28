package jp.co.ha.api.workout.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.workout.service.WorkoutUpdateApiService;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutUpdateApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutUpdateApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 運動記録更新API<br>
 * 本人の運動記録の実施日、メモ、種目、セットをまとめて更新する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkoutUpdateApiController
        extends BaseAppApiController<WorkoutUpdateApiRequest, WorkoutUpdateApiResponse>
        implements WorkoutApiErrors {

    /** 運動記録更新の入出力処理 */
    private final WorkoutUpdateApiService workoutUpdateApiService;

    /**
     * 入力検証と運動記録更新の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param workoutUpdateApiService
     *     運動記録更新の入出力処理
     */
    public WorkoutUpdateApiController(BeanValidator validator,
            WorkoutUpdateApiService workoutUpdateApiService) {
        super(validator);
        this.workoutUpdateApiService = workoutUpdateApiService;
    }

    /**
     * 本人の実績と明細を一括置換する。
     *
     * @param seqUserId
     *     パスで指定された利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @param body
     *     運動または種目の JSON 本文
     * @return 運動実績の更新結果
     * @throws BaseException
     *     入力検証または運動操作の利用判定に失敗した場合
     */
    @PutMapping(value = "/workouts/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WorkoutUpdateApiResponse> update(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @PathVariable("id") long id,
            @RequestBody byte[] body) throws BaseException {
        var request = new WorkoutUpdateApiRequest();
        request.setWorkoutId(id);
        super.validate(request, seqUserId, apiKey);

        workoutUpdateApiService.checkRequest(request);
        workoutUpdateApiService.validateInput(request, body);

        var response = new WorkoutUpdateApiResponse();
        workoutUpdateApiService.execute(request, response);
        return ok(response);
    }
}
