package jp.co.ha.business.workout.validator;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.dto.ExerciseInput;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.SetInput;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.db.dto.ExerciseDefinition;

/**
 * 両経路の共通検証で、不正な組合せ・未入力・保存桁の境界を検査する。
 *
 * @version 1.0.0
 */
public class WorkoutValidatorTest {

    /** 検証日の固定値 */
    private static final LocalDate TODAY = LocalDate.of(2025, 12, 28);
    /** 標準種目と本人の独自種目だけを想定したカタログ */
    private static final Map<Long, ExerciseDefinition> CATALOG = Map.of(
            1L, new ExerciseDefinition(1L, "STRENGTH", "筋トレ", "加重", "胸", "WEIGHTED"),
            2L, new ExerciseDefinition(2L, "STRENGTH", "筋トレ", "自重", "脚", "BODYWEIGHT"),
            3L, new ExerciseDefinition(3L, "WALK", "歩行", "歩行", null, "STEPS"),
            4L, new ExerciseDefinition(4L, "STRETCH", "柔軟", "柔軟", null, "TIME"));
    /** 最小の加重セット */
    private static final SetInput LIGHT = new SetInput(new BigDecimal("0.01"), 1, 0);

    /** 既定の分類・記録方法と部位だけを認める。 */
    @Test
    void validatesDefinitions() {
        WorkoutValidator.validateDefinition(new ExerciseInputDefinition("STRENGTH", "名".repeat(60), "脚", "BODYWEIGHT"));
        WorkoutValidator.validateDefinition(new ExerciseInputDefinition("RUN", "走る", null, "DISTANCE"));
        for (var item : List.of(
                new ExerciseInputDefinition(null, "名", null, "TIME"),
                new ExerciseInputDefinition("RUN", "名", null, null),
                new ExerciseInputDefinition("RUN", null, null, "TIME"),
                new ExerciseInputDefinition("RUN", "　", null, "TIME"),
                new ExerciseInputDefinition("RUN", "a".repeat(61), null, "TIME"),
                new ExerciseInputDefinition("RUN", "名", "脚", "TIME"),
                new ExerciseInputDefinition("RUN", "名", null, "WEIGHTED"),
                new ExerciseInputDefinition("UNKNOWN", "名", null, "TIME"),
                new ExerciseInputDefinition("STRENGTH", "名", null, "WEIGHTED"),
                new ExerciseInputDefinition("STRENGTH", "名", "不明", "WEIGHTED"),
                new ExerciseInputDefinition("STRENGTH", "名", "脚", "TIME"))) {
            assertThrows(WorkoutException.class, () -> WorkoutValidator.validateDefinition(item));
        }
    }

    /** 最大件数、日付、メモ長、空行、別所有者の種目を検証する。 */
    @Test
    void checksDateSizeAndOwner() {
        var valid = strength(1L, Collections.nCopies(50, LIGHT));
        WorkoutValidator.validate(new WorkoutInput(TODAY, "a".repeat(500), Collections.nCopies(30, valid)), CATALOG, TODAY);
        for (var input : List.of(
                new WorkoutInput(null, null, List.of(valid)),
                new WorkoutInput(TODAY.plusDays(1), null, List.of(valid)),
                new WorkoutInput(TODAY.withYear(1000), null, List.of(valid)),
                new WorkoutInput(TODAY, "a".repeat(501), List.of(valid)),
                new WorkoutInput(TODAY, null, null),
                new WorkoutInput(TODAY, null, List.of()),
                new WorkoutInput(TODAY, null, Collections.nCopies(31, valid)),
                new WorkoutInput(TODAY, null, Collections.singletonList(null)),
                new WorkoutInput(TODAY, null, List.of(strength(null, List.of(LIGHT)))),
                new WorkoutInput(TODAY, null, List.of(strength(999L, List.of(LIGHT)))),
                new WorkoutInput(TODAY, null, List.of(valid,
                        new ExerciseInput(4L, 1440, null, null, null, null, null))))) {
            assertThrows(WorkoutException.class, () -> WorkoutValidator.validate(input, CATALOG, TODAY));
        }
    }

    /** 加重・自重とセットごとの数値を検証する。 */
    @Test
    void checksSetFields() {
        check(strength(1L, List.of(LIGHT, new SetInput(new BigDecimal("9999.99"), 9999, 86400))));
        check(strength(2L, List.of(new SetInput(null, 5, null))));
        for (var value : List.of(new SetInput(null, 1, 0), new SetInput(BigDecimal.ZERO, 1, 0),
                new SetInput(new BigDecimal("0.001"), 1, 0), new SetInput(new BigDecimal("10000"), 1, 0),
                new SetInput(BigDecimal.ONE, null, 0), new SetInput(BigDecimal.ONE, 0, 0),
                new SetInput(BigDecimal.ONE, 10000, 0), new SetInput(BigDecimal.ONE, 1, -1),
                new SetInput(BigDecimal.ONE, 1, 86401))) {
            reject(strength(1L, List.of(value)));
        }
        reject(strength(1L, Collections.singletonList(null)));
        reject(strength(1L, Collections.nCopies(51, LIGHT)));
        reject(strength(1L, List.of()));
        reject(strength(1L, null));
        reject(strength(2L, List.of(LIGHT)));
        reject(new ExerciseInput(1L, 3, BigDecimal.ONE, null, null, null, null));
        reject(new ExerciseInput(1L, 3, null, 1, null, null, null));
        reject(new ExerciseInput(1L, 3, null, null, BigDecimal.ONE, null, null));
        reject(new ExerciseInput(1L, 3, null, null, null, "MEASURED", null));
    }

    /** 運動時間・歩数・距離・カロリーの上限と区分の対応を確認する。 */
    @Test
    void checksActivityFields() {
        check(new ExerciseInput(3L, 1440, new BigDecimal("9999.999"), 999999, new BigDecimal("99999.99"),
                "MEASURED", List.of()));
        check(new ExerciseInput(3L, 1, BigDecimal.ZERO, 0, BigDecimal.ZERO, "ESTIMATED", null));
        check(new ExerciseInput(4L, 1, null, null, null, null, null));
        reject(new ExerciseInput(3L, null, null, null, null, null, null));
        reject(new ExerciseInput(3L, 0, null, null, null, null, null));
        reject(new ExerciseInput(3L, 1441, null, null, null, null, null));
        reject(new ExerciseInput(3L, 3, null, null, null, null, List.of(LIGHT)));
        reject(new ExerciseInput(4L, 3, BigDecimal.ONE, null, null, null, null));
        reject(new ExerciseInput(4L, 3, null, 1, null, null, null));
        reject(new ExerciseInput(3L, 3, BigDecimal.ONE.negate(), null, null, null, null));
        reject(new ExerciseInput(3L, 3, null, 1000000, null, null, null));
        reject(new ExerciseInput(3L, 3, null, null, BigDecimal.TEN, null, null));
        reject(new ExerciseInput(3L, 3, null, null, null, "MEASURED", null));
        reject(new ExerciseInput(3L, 3, null, null, new BigDecimal("100000"), "MEASURED", null));
    }

    /**
     * 筋トレの入力を組み立てる。
     *
     * @param id
     *     種目ID
     * @param sets
     *     セット
     * @return 種目入力
     */
    private ExerciseInput strength(Long id, List<SetInput> sets) {
        return new ExerciseInput(id, 1, null, null, null, null, sets);
    }

    /**
     * 単一種目の検証を実施する。
     *
     * @param entry
     *     検証対象
     */
    private void check(ExerciseInput entry) {
        WorkoutValidator.validate(new WorkoutInput(TODAY, null, List.of(entry)), CATALOG, TODAY);
    }

    /**
     * 違反が業務エラーになることを確認する。
     *
     * @param entry
     *     検証対象
     */
    private void reject(ExerciseInput entry) {
        assertThrows(WorkoutException.class, () -> check(entry));
    }
}
