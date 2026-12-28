package jp.co.ha.api.workout.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.workout.service.ExerciseListApiService;
import jp.co.ha.business.api.healthinfoapp.request.ExerciseListApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.ExerciseListApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 運動種目一覧取得API<br>
 * 運動記録の入力候補として、標準種目と本人が登録した独自種目を返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class ExerciseListApiController
        extends BaseAppApiController<ExerciseListApiRequest, ExerciseListApiResponse>
        implements WorkoutApiErrors {

    /** 運動種目一覧取得の入出力処理 */
    private final ExerciseListApiService exerciseListApiService;

    /**
     * 入力検証と運動種目一覧取得の処理を受け取る。
     *
     * @param validator
     *     利用者IDとAPIキーの入力検証
     * @param exerciseListApiService
     *     運動種目一覧取得の入出力処理
     */
    public ExerciseListApiController(BeanValidator validator,
            ExerciseListApiService exerciseListApiService) {
        super(validator);
        this.exerciseListApiService = exerciseListApiService;
    }

    /**
     * 選択可能な種目を返す。
     *
     * @param seqUserId
     *     パスで指定された利用者ID
     * @param apiKey
     *     外部APIキー
     * @return 選択可能な種目の一覧
     * @throws BaseException
     *     入力検証または運動操作の利用判定に失敗した場合
     */
    @GetMapping("/exercises")
    public ResponseEntity<ExerciseListApiResponse> exercises(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey) throws BaseException {
        var request = new ExerciseListApiRequest();
        super.validate(request, seqUserId, apiKey);

        exerciseListApiService.checkRequest(request);

        var response = new ExerciseListApiResponse();
        exerciseListApiService.execute(request, response);
        return ok(response);
    }
}
