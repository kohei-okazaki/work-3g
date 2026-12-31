package jp.co.ha.business.workout.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import jp.co.ha.business.db.crud.AiHealthInvalidationService;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.dto.ExerciseInput;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.SetInput;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.db.dto.ExerciseDefinition;
import jp.co.ha.db.dto.WorkoutLine;
import jp.co.ha.db.dto.WorkoutSummary;
import jp.co.ha.db.entity.ExerciseMt;
import jp.co.ha.db.entity.Workout;
import jp.co.ha.db.mapper.ExerciseMtMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.WorkoutMapper;
import jp.co.ha.db.mapper.WorkoutExerciseMapper;
import jp.co.ha.db.mapper.WorkoutSetMapper;

/**
 * 共通の運動サービスがすべての入力を検証してから明細を書き込むことを確認する。
 *
 * @version 1.0.0
 */
public class WorkoutServiceTest {

    /** 架空の実施日 */
    private static final LocalDate DAY = LocalDate.of(2025, 12, 28);
    /** 種目の利用範囲 */
    private ExerciseMtMapper catalog = mock(ExerciseMtMapper.class);
    /** 実績 */
    private WorkoutMapper workouts = mock(WorkoutMapper.class);
    /** 実施種目 */
    private WorkoutExerciseMapper entries = mock(WorkoutExerciseMapper.class);
    /** セット */
    private WorkoutSetMapper sets = mock(WorkoutSetMapper.class);
    /** 期間内の測定 */
    private HealthInfoMapper measurements = mock(HealthInfoMapper.class);
    /** AI健康分析の失効処理 */
    private final AiHealthInvalidationService invalidationService = mock(AiHealthInvalidationService.class);
    /** 検証対象 */
    private WorkoutService workoutService = new WorkoutService(
            invalidationService, catalog, workouts, entries, sets, measurements);

    /** 許可のない種目が末尾でも、全体を保存しない。 */
    @Test
    void registersAndReplacesOnlyOwnedExercises() {
        var definition = new ExerciseInputDefinition("STRENGTH", "腕立て", "胸", "BODYWEIGHT");
        var duplicate = new DuplicateKeyException("duplicate");
        when(catalog.insert(any())).thenAnswer(call -> {
            var row = call.<ExerciseMt>getArgument(0);
            assertEquals(7L, row.getSeqUserId());
            row.setExerciseId(15L);
            return 1;
        }).thenThrow(duplicate);
        assertEquals(15L, workoutService.addExercise(7, definition));
        var failure = assertThrows(WorkoutException.class, () -> workoutService.addExercise(7, definition));
        assertSame(duplicate, failure.getCause());
        assertEquals("この種目名は使用済みです。器具などを含めて区別してください。", failure.getMessage());
        when(catalog.findAvailable(7)).thenReturn(List.of(
                new ExerciseDefinition(15L, "STRENGTH", "筋トレ", "腕立て", "胸", "BODYWEIGHT"),
                new ExerciseDefinition(11L, "WALK", "歩行", "歩行", null, "STEPS")));
        assertEquals(2, workoutService.exercises(7).size());
        var walk = new ExerciseInput(11L, 10, null, 1200, null, null, null);
        var push = new ExerciseInput(15L, 10, null, null, null, null, List.of(new SetInput(null, 20, 60)));
        var foreign = new ExerciseInput(16L, 10, null, null, null, null, null);
        var invalid = new WorkoutInput(DAY, null, List.of(walk, foreign));
        assertThrows(WorkoutException.class, () -> workoutService.register(7L, invalid));
        assertThrows(WorkoutException.class, () -> workoutService.update(7L, 1, invalid));
        verifyNoInteractions(workouts, entries, sets);
        when(workouts.insert(any())).thenAnswer(call -> {
            call.<Workout>getArgument(0).setWorkoutId(1L);
            return 1;
        });
        when(entries.insert(any())).thenReturn(1);
        when(sets.insert(any())).thenReturn(1);
        var input = new WorkoutInput(DAY, null, List.of(walk, push));
        assertEquals(1L, workoutService.register(7L, input));
        verify(sets).insert(new jp.co.ha.db.entity.WorkoutSet(1L, 2, 1, null, 20, 60));
        when(workouts.lockDate(7, 1)).thenReturn(DAY.minusDays(1), DAY.minusDays(1), DAY);
        when(workouts.update(any())).thenReturn(0, 1);
        assertThrows(WorkoutException.class, () -> workoutService.update(7, 1, input));
        verify(entries, never()).deleteForUpdate(anyLong(), anyLong());
        workoutService.update(7, 1, input);
        verify(entries).deleteForUpdate(7, 1);
        when(workouts.markDeleted(7, 1)).thenReturn(1, 0);
        workoutService.delete(7, 1);
        assertThrows(WorkoutException.class, () -> workoutService.delete(7, 1));
        verify(invalidationService, times(2)).changed(7, DAY, null);
        verify(invalidationService).changed(7, DAY, DAY.minusDays(1));
        verifyNoMoreInteractions(invalidationService);
    }

    /** ページ境界、欠測、期間と詳細復元を検証する。 */
    @Test
    void readsOnlyScopedHistory() {
        assertThrows(WorkoutException.class, () -> workoutService.history(7, null, -1));
        assertThrows(WorkoutException.class, () -> workoutService.detail(7, 1));
        assertFalse(workoutService.history(7, 2L, 0).hasNext());
        when(workouts.history(7L, null, 20, 21)).thenReturn(Collections.nCopies(21,
                new WorkoutSummary(1L, DAY, "歩行", 10)));
        assertTrue(workoutService.history(7, null, 1).hasNext());
        var lines = List.of(new WorkoutLine(1L, DAY, null, 1, 15L, "腕立て", "胸", "BODYWEIGHT",
                10, null, null, null, null, 1, null, 20, 60, DAY.atStartOfDay()),
                new WorkoutLine(1L, DAY, null, 2, 11L, "歩行", null, "STEPS",
                        10, null, 1200, null, null, null, null, null, null, DAY.atStartOfDay()));
        when(workouts.findLines(7L, 1L, null, null)).thenReturn(lines);
        var input = workoutService.detail(7, 1).workout();
        assertEquals(List.of(new SetInput(null, 20, 60)), input.exercises().getFirst().sets());
        assertTrue(input.exercises().getLast().sets().isEmpty());
        assertThrows(WorkoutException.class, () -> workoutService.analyze(7, DAY, DAY.minusDays(1)));
        assertThrows(WorkoutException.class, () -> workoutService.analyze(7, DAY.withYear(999), DAY));
        assertThrows(WorkoutException.class, () -> workoutService.analyze(7, DAY, DAY.withYear(9999)));
        assertThrows(WorkoutException.class, () -> workoutService.analyze(7, DAY.minusDays(366), DAY));
        verifyNoInteractions(measurements);
        assertFalse(workoutService.analyze(7, DAY.minusDays(365), DAY).hasWorkouts());
        verify(measurements).findDailyMeasurements(7L, DAY.minusDays(365), DAY.plusDays(1), DAY.minusDays(365), DAY.minusDays(365));
    }
}
