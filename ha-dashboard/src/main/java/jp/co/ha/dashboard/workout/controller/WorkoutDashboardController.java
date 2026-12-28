package jp.co.ha.dashboard.workout.controller;

import java.time.LocalDate;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.view.DashboardView;
import jp.co.ha.dashboard.workout.service.WorkoutDashboardService;

/**
 * ログイン本人の運動実績と筋トレ分析画面を提供する。
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("/workouts")
public class WorkoutDashboardController implements BaseWebController {

    /** 運動の画面処理 */
    private final WorkoutDashboardService workoutDashboardService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param workoutDashboardService
     *     運動の画面処理
     */
    WorkoutDashboardController(WorkoutDashboardService workoutDashboardService) {
        this.workoutDashboardService = workoutDashboardService;
    }

    /**
     * 運動履歴を表示する。
     *
     * @param principal
     *     認証済みの本人
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @param model
     *     表示用データ
     * @return 履歴画面
     */
    @GetMapping
    public String history(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam(name = "exerciseId", required = false) Long exerciseId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            Model model) {
        workoutDashboardService.history(principal.getSeqUserId(), exerciseId, page, model);
        return getView(model, DashboardView.WORKOUT_HISTORY);
    }

    /**
     * 運動の新規・編集・再利用画面を表示する。
     *
     * @param principal
     *     認証済みの本人
     * @param editId
     *     編集する実績ID。新規時は未指定
     * @param copyId
     *     再利用元のID。新規時は未指定
     * @param model
     *     表示用データ
     * @return 入力画面
     */
    @GetMapping("/input")
    public String input(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam(name = "editId", required = false) Long editId,
            @RequestParam(name = "copyId", required = false) Long copyId,
            Model model) {
        workoutDashboardService.form(principal.getSeqUserId(), false, editId, copyId, model);
        return getView(model, DashboardView.WORKOUT_INPUT);
    }

    /**
     * 筋トレのセット入力から開始する。
     *
     * @param principal
     *     認証済みの本人
     * @param model
     *     表示用データ
     * @return トレーニング登録画面
     */
    @GetMapping("/training")
    public String training(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            Model model) {
        workoutDashboardService.form(principal.getSeqUserId(), true, null, null, model);
        return getView(model, DashboardView.WORKOUT_TRAINING);
    }

    /**
     * 本人の実績を表示する。
     *
     * @param principal
     *     認証済みの本人
     * @param id
     *     対象の実績ID
     * @param model
     *     表示用データ
     * @return 詳細画面
     */
    @GetMapping("/{id}")
    public String detail(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            @PathVariable("id") long id,
            Model model) {
        workoutDashboardService.detail(principal.getSeqUserId(), id, model);
        return getView(model, DashboardView.WORKOUT_DETAIL);
    }

    /**
     * 本人の期間別分析を表示する。
     *
     * @param principal
     *     認証済みの本人
     * @param from
     *     初日
     * @param to
     *     末日
     * @param exerciseId
     *     運動種目ID
     * @param model
     *     表示用データ
     * @return 分析画面
     */
    @GetMapping("/analysis")
    public String analysis(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam(name = "from", required = false) LocalDate from,
            @RequestParam(name = "to", required = false) LocalDate to,
            @RequestParam(name = "exerciseId", required = false) Long exerciseId,
            Model model) {
        workoutDashboardService.analysis(principal.getSeqUserId(), from, to, exerciseId, model);
        return getView(model, DashboardView.WORKOUT_ANALYSIS);
    }

    /**
     * 選択中の種目の直近実績を返す。
     *
     * @param principal
     *     認証済みの本人
     * @param exerciseId
     *     運動種目ID
     * @return 直近実績のJSON
     */
    @GetMapping(value = "/previous", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public String previous(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam(name = "exerciseId", required = true) Long exerciseId) {
        return workoutDashboardService.previous(principal.getSeqUserId(), exerciseId);
    }

    /**
     * 新規または編集中の記録を保存する。
     *
     * @param principal
     *     認証済みの本人
     * @param editId
     *     編集する実績ID。新規時は未指定
     * @param body
     *     入力したJSON本文
     * @return 保存した実績ID
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public long save(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam(name = "editId", required = false) Long editId,
            @RequestBody byte[] body) {
        return workoutDashboardService.save(principal.getSeqUserId(), editId, body);
    }

    /**
     * 独自種目を追加する。
     *
     * @param principal
     *     認証済みの本人
     * @param body
     *     入力したJSON本文
     * @return 追加した種目ID
     */
    @PostMapping(value = "/exercises", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public long addExercise(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestBody byte[] body) {
        return workoutDashboardService.addExercise(principal.getSeqUserId(), body);
    }

    /**
     * 本人の記録を削除し履歴へ戻る。
     *
     * @param principal
     *     認証済みの本人
     * @param id
     *     対象の実績ID
     * @return 履歴へのリダイレクト
     */
    @PostMapping("/{id}/delete")
    public String delete(
            @AuthenticationPrincipal DashboardAuthInfo principal,
            @PathVariable("id") long id) {
        workoutDashboardService.delete(principal.getSeqUserId(), id);
        return redirectView(DashboardView.WORKOUT_HISTORY);
    }

    /**
     * 入力値や例外本文を含めず、画面から復帰できる案内を返す。
     *
     * @param error
     *     入力・対象の不一致
     * @return エラー画面
     */
    @ExceptionHandler(value = { WorkoutException.class, MethodArgumentTypeMismatchException.class }, produces = "text/html")
    public ModelAndView invalidPage(Exception error) {
        var page = new ModelAndView("workout/invalid");
        page.setStatus(HttpStatus.BAD_REQUEST);
        page.addObject("message", error instanceof WorkoutException ? error.getMessage() : "検索条件を確認してください。");
        return page;
    }

    /**
     * 登録失敗時は入力をブラウザーに残して再入力を求める。
     *
     * @param error
     *     入力の問題
     * @return 入力エラーの案内
     */
    @ExceptionHandler(value = WorkoutException.class, produces = "application/json")
    public ResponseEntity<Map<String, String>> invalidInput(WorkoutException error) {
        return ResponseEntity.badRequest().body(Map.of("message", error.getMessage()));
    }
}
