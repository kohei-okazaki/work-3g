package jp.co.ha.dashboard.workout.service.impl;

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
import jp.co.ha.dashboard.workout.service.WorkoutDashboardService;
import jp.co.ha.db.dto.ExerciseDefinition;

/**
 * 画面の入力と表示を組み立て、記録と分析は共通業務処理に委ねる。
 *
 * @version 1.0.0
 */
@Service
public class WorkoutDashboardServiceImpl implements WorkoutDashboardService {

    /** 運動実績の共通処理 */
    private final WorkoutService workoutService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param workoutService
     *     運動実績の共通処理
     */
    WorkoutDashboardServiceImpl(WorkoutService workoutService) {
        this.workoutService = workoutService;
    }

    @Override
    public void history(long userId, Long exerciseId, int page, Model model) {
        model.addAttribute("catalog", workoutService.exercises(userId));
        model.addAttribute("selected", exerciseId);
        model.addAttribute("page", page);
        model.addAttribute("result", workoutService.history(userId, exerciseId, page));
    }

    @Override
    public void form(long userId, boolean training, Long editId, Long copyId, Model model) {
        var catalog = workoutService.exercises(userId);
        model.addAttribute("catalog", catalog);
        model.addAttribute("parts", WorkoutValidator.BODY_PARTS);
        model.addAttribute("training", training);
        model.addAttribute("editId", editId);
        var today = DateTimeUtil.getSysDate().toLocalDate();
        model.addAttribute("today", today);
        Long source = editId == null ? copyId : editId;
        if (source != null) {
            var original = workoutService.detail(userId, source).workout();
            model.addAttribute("initial", WorkoutJson.write(original));
            model.addAttribute("date", editId == null ? today : original.date());
            model.addAttribute("memo", original.memo());
        } else {
            model.addAttribute("date", today);
        }
    }

    @Override
    public void detail(long userId, long id, Model model) {
        var record = workoutService.detail(userId, id);
        model.addAttribute("record", record);
        model.addAttribute("catalog", workoutService.exercises(userId).stream()
                .collect(Collectors.toMap(ExerciseDefinition::exerciseId, Function.identity())));
    }

    @Override
    public String previous(long userId, Long exerciseId) {
        var rows = workoutService.history(userId, exerciseId, 0).history();
        if (rows.isEmpty()) {
            return "{}";
        }
        var workout = workoutService.detail(userId, rows.getFirst().workoutId()).workout();
        var entries = workout.exercises().stream().filter(entry -> entry.exerciseId().equals(exerciseId)).toList();
        return WorkoutJson.write(Map.of("date", workout.date(), "exercises", entries));
    }

    @Override
    public long save(long userId, Long editId, byte[] body) {
        var input = WorkoutJson.read(body, WorkoutInput.class);
        if (editId == null) {
            return workoutService.register(userId, input);
        }
        workoutService.update(userId, editId, input);
        return editId;
    }

    @Override
    public long addExercise(long userId, byte[] body) {
        return workoutService.addExercise(userId, WorkoutJson.read(body, ExerciseInputDefinition.class));
    }

    @Override
    public void delete(long userId, long id) {
        workoutService.delete(userId, id);
    }

    @Override
    public void analysis(long userId, LocalDate from, LocalDate to, Long exerciseId, Model model) {
        var today = DateTimeUtil.getSysDate().toLocalDate();
        var start = from == null ? today.minusDays(29) : from;
        var end = to == null ? today : to;
        var report = workoutService.analyze(userId, start, end);
        model.addAttribute("today", today);
        model.addAttribute("from", start);
        model.addAttribute("to", end);
        model.addAttribute("report", report);
        var selected = report.strength().stream()
                .filter(item -> exerciseId == null || exerciseId == item.exerciseId()).findFirst();
        selected.ifPresent(item -> model.addAttribute("selected", item));
    }
}
