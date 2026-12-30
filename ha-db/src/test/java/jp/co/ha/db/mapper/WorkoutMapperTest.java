package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import jp.co.ha.db.dto.ExerciseDefinition;
import jp.co.ha.db.dto.WorkoutLine;
import jp.co.ha.db.dto.WorkoutSummary;
import jp.co.ha.db.entity.ExerciseMt;
import jp.co.ha.db.entity.Workout;
import jp.co.ha.db.entity.WorkoutExercise;
import jp.co.ha.db.entity.WorkoutSet;

/**
 * 運動用 XML の条件とバインド順、採番先、外部結合列の対応を検証する。
 *
 * @version 1.0.0
 */
public class WorkoutMapperTest {

    /** 保存用の親行と明細の値を列の順序でバインドする。 */
    @Test
    void bindsAllDetailsAndGeneratedKeys() {
        var date = LocalDate.of(2025, 12, 28);
        var owner = new Workout(7, date, "確認");
        owner.setWorkoutId(11L);
        assertEquals(7L, owner.getSeqUserId());
        assertEquals(11L, owner.getWorkoutId());
        assertEquals(date, owner.getDate());
        assertEquals("確認", owner.getMemo());
        assertSql(WorkoutMapper.class, "insert", owner, "seqUserId", "date", "memo");
        var update = assertSql(WorkoutMapper.class, "update", owner, "date", "memo", "seqUserId", "workoutId");
        assertTrue(update.contains("WHERE SEQ_USER_ID = ? AND SEQ_WORKOUT_ID = ? AND DELETE_FLAG = FALSE"));
        var exercise = new ExerciseMt(7, "STRENGTH", "懸垂", "背中", "BODYWEIGHT");
        exercise.setExerciseId(9L);
        assertEquals(7L, exercise.getSeqUserId());
        assertEquals(9L, exercise.getExerciseId());
        assertEquals("STRENGTH", exercise.getCategory());
        assertEquals("懸垂", exercise.getName());
        assertEquals("背中", exercise.getBodyPart());
        assertEquals("BODYWEIGHT", exercise.getRecordType());
        assertSql(ExerciseMtMapper.class, "insert", exercise, "seqUserId", "category", "name", "bodyPart", "recordType");
        var entry = new WorkoutExercise(11L, 1, 9L, 15, null, null, null, null);
        assertSql(WorkoutExerciseMapper.class, "insert", entry, "workoutId", "exerciseNo", "exerciseId",
                "minutes", "distanceKm", "steps", "calories", "calorieSource");
        var set = new WorkoutSet(11L, 1, 2, BigDecimal.TEN, 12, 60);
        assertSql(WorkoutSetMapper.class, "insert", set, "workoutId", "exerciseNo", "setNo", "weightKg",
                "repetitions", "restSeconds");
    }

    /** 所有者・未削除を全経路で必要とし、明細の件数に依存しないページングを維持する。 */
    @Test
    void scopesPeriodAndPage() {
        var key = Map.of("seqUserId", 7L, "id", 11L);
        assertTrue(assertSql(WorkoutMapper.class, "markDeleted", key, "seqUserId", "id")
                .contains("WHERE SEQ_USER_ID = ? AND SEQ_WORKOUT_ID = ? AND DELETE_FLAG = FALSE"));
        assertTrue(assertSql(WorkoutExerciseMapper.class, "deleteForUpdate", key, "seqUserId", "id")
                .contains("WHERE W.SEQ_USER_ID = ? AND W.SEQ_WORKOUT_ID = ? AND W.DELETE_FLAG = FALSE"));
        var filter = Map.of("seqUserId", 7L, "exerciseId", 11L, "offset", 20L, "limit", 21);
        var history = assertSql(WorkoutMapper.class, "history", filter, "seqUserId", "exerciseId", "limit", "offset");
        assertTrue(history.contains("W.SEQ_USER_ID = ? AND W.DELETE_FLAG = FALSE AND EXISTS"));
        assertTrue(history.contains("ORDER BY W.WORKOUT_DATE DESC, W.SEQ_WORKOUT_ID DESC LIMIT ? OFFSET ? ) P JOIN"));
        var day = LocalDate.of(2025, 12, 28);
        assertTrue(assertSql(WorkoutMapper.class, "findLines", Map.of("seqUserId", 7L, "from", day, "to", day),
                "seqUserId", "from", "to").contains("AND W.WORKOUT_DATE BETWEEN ? AND ?"));
        assertTrue(assertSql(WorkoutMapper.class, "findLines", Map.of("seqUserId", 7L, "workoutId", 1L),
                "seqUserId", "workoutId").contains("W.DELETE_FLAG = FALSE AND W.SEQ_WORKOUT_ID = ?"));
        assertTrue(assertSql(ExerciseMtMapper.class, "findAvailable", key, "seqUserId")
                .contains("E.SEQ_USER_ID IS NULL OR E.SEQ_USER_ID = ?"));
        var config = new Configuration();
        config.addMapper(WorkoutMapper.class);
        config.addMapper(ExerciseMtMapper.class);
        var result = config.getMappedStatement(WorkoutMapper.class.getName() + ".findLines").getResultMaps().getFirst();
        assertEquals(WorkoutLine.class, result.getType());
        assertEquals(List.of("SEQ_WORKOUT_ID", "WORKOUT_DATE", "MEMO", "EXERCISE_NO", "SEQ_EXERCISE_ID",
                "EXERCISE_NAME", "BODY_PART", "RECORD_TYPE", "DURATION_MINUTES", "DISTANCE_KM", "STEPS", "CALORIES",
                "CALORIE_SOURCE", "SET_NO", "WEIGHT_KG", "REPETITIONS", "REST_SECONDS", "UPDATE_DATE"),
                result.getConstructorResultMappings().stream().map(mapping -> mapping.getColumn()).toList());
        assertEquals(ExerciseDefinition.class, config.getMappedStatement(ExerciseMtMapper.class.getName()
                + ".findAvailable").getResultMaps().getFirst().getType());
        assertEquals(WorkoutSummary.class, config.getMappedStatement(WorkoutMapper.class.getName()
                + ".history").getResultMaps().getFirst().getType());
    }

    /**
     * 実際の XML に対する引数と値の参照順を検証する。
     *
     * @param mapper
     *     対象Mapper
     * @param statement
     *     SQLの用途
     * @param argument
     *     保存行または条件
     * @param parameters
     *     バインド順
     * @return 空白を整形したSQL
     */
    private String assertSql(Class<?> mapper, String statement, Object argument, String... parameters) {
        var config = new Configuration();
        config.addMapper(mapper);
        BoundSql bound = config.getMappedStatement(mapper.getName() + "." + statement).getBoundSql(argument);
        assertSame(argument, bound.getParameterObject());
        assertEquals(List.of(parameters), bound.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
        return bound.getSql().replaceAll("\\s+", " ").strip();
    }
}
