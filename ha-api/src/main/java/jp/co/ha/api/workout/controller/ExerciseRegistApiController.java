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
import jp.co.ha.api.workout.service.ExerciseRegistApiService;
import jp.co.ha.business.api.healthinfoapp.request.ExerciseRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.ExerciseRegistApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 運動種目登録API<br>
 * 本人だけが利用できる独自の運動種目を登録する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class ExerciseRegistApiController
        extends BaseAppApiController<ExerciseRegistApiRequest, ExerciseRegistApiResponse>
        implements WorkoutApiErrors {

    /** 運動種目登録の入出力処理 */
    private final ExerciseRegistApiService exerciseRegistApiService;

    /**
     * 入力検証と運動種目登録の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param exerciseRegistApiService
     *     運動種目登録の入出力処理
     */
    public ExerciseRegistApiController(BeanValidator validator,
            ExerciseRegistApiService exerciseRegistApiService) {
        super(validator);
        this.exerciseRegistApiService = exerciseRegistApiService;
    }

    /**
     * 所有者を固定して独自種目を追加する。
     *
     * @param seqUserId
     *     パスで指定された利用者ID
     * @param apiKey
     *     外部APIキー
     * @param body
     *     運動または種目の JSON 本文
     * @return 追加した運動種目ID
     * @throws BaseException
     *     入力検証または運動操作の利用判定に失敗した場合
     */
    @PostMapping(value = "/exercises", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ExerciseRegistApiResponse> addExercise(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestBody byte[] body) throws BaseException {
        var request = new ExerciseRegistApiRequest();
        super.validate(request, seqUserId, apiKey);

        exerciseRegistApiService.checkRequest(request);
        exerciseRegistApiService.validateInput(request, body);

        var response = new ExerciseRegistApiResponse();
        exerciseRegistApiService.execute(request, response);
        return ok(response);
    }
}
