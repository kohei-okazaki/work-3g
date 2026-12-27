package jp.co.ha.business.api.workout;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.dto.ExerciseInput;
import jp.co.ha.business.workout.dto.SetInput;
import jp.co.ha.business.workout.dto.WorkoutInput;

/**
 * 画面と外部 API で共有する運動入力を、確定した値のまま復元できることを確認する。
 *
 * @version 1.0.0
 */
public class WorkoutJsonTest {

    /** 送信元が入力を編集しても、検証したセット・種目・メモが保持される。 */
    @Test
    void keepsSnapshotAndRoundTrips() {
        var sets = new ArrayList<>(List.of(new SetInput(new BigDecimal("45.25"), 7, 30)));
        var entries = new ArrayList<>(List.of(new ExerciseInput(1L, 20, null, null, null, null, sets)));
        var input = new WorkoutInput(LocalDate.of(2025, 12, 29), "器具と回数を確認", entries);
        sets.clear();
        entries.clear();
        var body = WorkoutJson.write(input);
        assertTrue(body.contains("\"weight_kg\":45.25"));
        assertTrue(body.contains("\"exercise_id\":1"));
        var restored = WorkoutJson.read(body.getBytes(StandardCharsets.UTF_8), WorkoutInput.class);
        assertEquals(input, restored);
        assertThrows(UnsupportedOperationException.class, () -> restored.exercises().clear());
        assertThrows(UnsupportedOperationException.class, () -> restored.exercises().getFirst().sets().clear());
    }

    /** レコードがない場合、項目の追加、暗黙の整数変換、連結 JSON を拒否する。 */
    @Test
    void rejectsInvalidBodies() {
        for (var body : List.of("null", "", "{} {}", "{\"user_id\":1}", "{\"seq_user_id\":1}",
                "{\"exercises\":[{\"minutes\":2.9}]}", "{\"exercises\":[{\"steps\":\"1\"}]}")) {
            assertThrows(WorkoutException.class, () ->
                    WorkoutJson.read(body.getBytes(StandardCharsets.UTF_8), WorkoutInput.class));
        }
    }
}
