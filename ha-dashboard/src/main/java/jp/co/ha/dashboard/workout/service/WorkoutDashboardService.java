package jp.co.ha.dashboard.workout.service;

import java.time.LocalDate;
import org.springframework.ui.Model;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import jp.co.ha.business.api.workout.WorkoutJson;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.business.workout.service.WorkoutService;
import jp.co.ha.business.workout.validator.WorkoutValidator;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.ExerciseDefinition;

/**
 * 画面の入力と表示を組み立て、記録と分析は共通業務処理に委ねる。
 *
 * @version 1.0.0
 */
@Service
public class WorkoutDashboardService {

    /** 運動実績の共通処理 */
    private final WorkoutService workoutService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param workoutService
     *     運動実績の共通処理
     */
    WorkoutDashboardService(WorkoutService workoutService) {
        this.workoutService = workoutService;
    }

    /**
     * 履歴と種目の候補を用意する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @param model
     *     表示用データ
     */
    public void history(long seqUserId, Long exerciseId, int page, Model model) {
        model.addAttribute("catalog", workoutService.exercises(seqUserId));
        model.addAttribute("selected", exerciseId);
        model.addAttribute("page", page);
        model.addAttribute("result", workoutService.history(seqUserId, exerciseId, page));
    }

    /**
     * 新規・編集・再利用の初期値を設定する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param training
     *     筋トレから入力を開始する場合はtrue
     * @param editId
     *     編集する実績ID。新規時は未指定
     * @param copyId
     *     再利用元のID。新規時は未指定
     * @param model
     *     表示用データ
     */
    public void form(long seqUserId, boolean training, Long editId, Long copyId, Model model) {
        var catalog = workoutService.exercises(seqUserId);
        model.addAttribute("catalog", catalog);
        model.addAttribute("parts", WorkoutValidator.BODY_PARTS);
        model.addAttribute("training", training);
        model.addAttribute("editId", editId);
        var today = DateTimeUtil.getSysDate().toLocalDate();
        model.addAttribute("today", today);
        Long source = editId == null ? copyId : editId;
        if (source != null) {
            var original = workoutService.detail(seqUserId, source).workout();
            model.addAttribute("initial", WorkoutJson.write(original));
            model.addAttribute("date", editId == null ? today : original.date());
            model.addAttribute("memo", original.memo());
        } else {
            model.addAttribute("date", today);
        }
    }

    /**
     * 所有者を限定して実績と種目名を表示する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     * @param model
     *     表示用データ
     */
    public void detail(long seqUserId, long id, Model model) {
        var record = workoutService.detail(seqUserId, id);
        model.addAttribute("record", record);
        model.addAttribute("catalog", workoutService.exercises(seqUserId).stream()
                .collect(Collectors.toMap(ExerciseDefinition::exerciseId, Function.identity())));
    }

    /**
     * 選択した種目の直近の実施内容だけを取得する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param exerciseId
     *     運動種目ID
     * @return 前回の実施日と明細を含むJSON
     */
    public String previous(long seqUserId, Long exerciseId) {
        var rows = workoutService.history(seqUserId, exerciseId, 0).history();
        if (rows.isEmpty()) {
            return "{}";
        }
        var workout = workoutService.detail(seqUserId, rows.getFirst().workoutId()).workout();
        var entries = workout.exercises().stream().filter(entry -> entry.exerciseId().equals(exerciseId)).toList();
        return WorkoutJson.write(Map.of("date", workout.date(), "exercises", entries));
    }

    /**
     * 本人の新規登録または編集を共通業務層に依頼する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param editId
     *     編集する実績ID。新規時は未指定
     * @param body
     *     入力したJSON本文
     * @return 保存した実績ID
     */
    public long save(long seqUserId, Long editId, byte[] body) {
        var input = WorkoutJson.read(body, WorkoutInput.class);
        if (editId == null) {
            return workoutService.register(seqUserId, input);
        }
        workoutService.update(seqUserId, editId, input);
        return editId;
    }

    /**
     * 本人専用の種目を追加する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param body
     *     入力したJSON本文
     * @return 追加した種目ID
     */
    public long addExercise(long seqUserId, byte[] body) {
        return workoutService.addExercise(seqUserId, WorkoutJson.read(body, ExerciseInputDefinition.class));
    }

    /**
     * 本人の実績を履歴から削除する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     */
    public void delete(long seqUserId, long id) {
        workoutService.delete(seqUserId, id);
    }

    /**
     * 集計結果を用意し、表示する種目を一つに絞る。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param from
     *     初日
     * @param to
     *     末日
     * @param exerciseId
     *     運動種目ID
     * @param model
     *     表示用データ
     */
    public void analysis(long seqUserId, LocalDate from, LocalDate to, Long exerciseId, Model model) {
        var today = DateTimeUtil.getSysDate().toLocalDate();
        var start = from == null ? today.minusDays(29) : from;
        var end = to == null ? today : to;
        var report = workoutService.analyze(seqUserId, start, end);
        model.addAttribute("today", today);
        model.addAttribute("from", start);
        model.addAttribute("to", end);
        model.addAttribute("report", report);
        var selected = report.strength().stream()
                .filter(item -> exerciseId == null || exerciseId == item.exerciseId()).findFirst();
        selected.ifPresent(item -> model.addAttribute("selected", item));
    }
}
