package jp.co.ha.api.workout.controller;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import jp.co.ha.api.workout.service.WorkoutApiService;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 外部キーで本人の運動記録と独自種目を扱う一般 API。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkoutApiController {

    /** 運動 API の利用判定と入出力 */
    private final WorkoutApiService workoutApiService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param workoutApiService
     *     運動 API の利用判定と入出力
     */
    WorkoutApiController(WorkoutApiService workoutApiService) {
        this.workoutApiService = workoutApiService;
    }

    /**
     * 選択可能な種目を返す。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    @GetMapping("/exercises")
    public String exercises(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey) throws BaseException {
        return workoutApiService.exercises(seqUserId, apiKey);
    }

    /**
     * 所有者を固定して独自種目を追加する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    @PostMapping(value = "/exercises", consumes = MediaType.APPLICATION_JSON_VALUE)
    public String addExercise(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestBody byte[] body) throws BaseException {
        return workoutApiService.addExercise(seqUserId, apiKey, body);
    }

    /**
     * 全種目を検証して実績を登録する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    @PostMapping(value = "/workouts", consumes = MediaType.APPLICATION_JSON_VALUE)
    public String register(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestBody byte[] body) throws BaseException {
        return workoutApiService.register(seqUserId, apiKey, body);
    }

    /**
     * 本人の実績と明細を一括置換する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    @PutMapping(value = "/workouts/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public String update(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @PathVariable("id") long id,
            @RequestBody byte[] body) throws BaseException {
        return workoutApiService.update(seqUserId, apiKey, id, body);
    }

    /**
     * 本人の実績を論理削除する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    @DeleteMapping("/workouts/{id}")
    public String delete(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @PathVariable("id") long id) throws BaseException {
        return workoutApiService.delete(seqUserId, apiKey, id);
    }

    /**
     * 種目を指定した場合は該当する実績に絞り込む。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    @GetMapping("/workouts")
    public String history(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestParam(name = "exercise_id", required = false) Long exerciseId,
            @RequestParam(name = "page", defaultValue = "0") int page) throws BaseException {
        return workoutApiService.history(seqUserId, apiKey, exerciseId, page);
    }

    /**
     * 編集・再利用できる単位で実績を復元する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    @GetMapping("/workouts/{id}")
    public String detail(
            @PathVariable("seq_user_id") long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @PathVariable("id") long id) throws BaseException {
        return workoutApiService.detail(seqUserId, apiKey, id);
    }

    /**
     * 存在や入力の詳細を開示せず、認証情報・メモをログや通知に渡さない。
     *
     * @return 共通の入力エラー形式
     */
    @ExceptionHandler({ WorkoutException.class, BaseException.class, ServletRequestBindingException.class,
            HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> invalidRequest() {
        return Map.of("result", "1", "error", Map.of("code", "CW0017", "detail", "利用権限または運動の入力内容を確認してください。"));
    }
}
