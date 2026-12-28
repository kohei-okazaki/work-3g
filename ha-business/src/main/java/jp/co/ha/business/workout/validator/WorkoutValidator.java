package jp.co.ha.business.workout.validator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.dto.ExerciseInput;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.SetInput;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.db.dto.ExerciseDefinition;

/**
 * 運動の登録元によらず同じ種目・入力範囲・所有者条件を適用する。
 *
 * @version 1.0.0
 */
public final class WorkoutValidator {

    /** 入力可能な筋トレの対象部位 */
    public static final List<String> BODY_PARTS = List.of("胸", "背中", "肩", "腕", "腹部", "脚", "全身");

    /** 判定は状態を保持しない。 */
    private WorkoutValidator() {
    }

    /**
     * 独自種目の分類と記録方法の組を検証する。
     *
     * @param definition
     *     独自種目の入力
     */
    public static void validateDefinition(ExerciseInputDefinition definition) {
        require(definition.category() != null && definition.recordType() != null, "分類と記録方法を選んでください。");
        String name = definition.name();
        require(name != null && !name.isBlank() && name.length() <= 60, "種目名は60文字以内で入力してください。");
        if ("STRENGTH".equals(definition.category())) {
            require(definition.bodyPart() != null && BODY_PARTS.contains(definition.bodyPart()) && List.of("WEIGHTED", "BODYWEIGHT")
                    .contains(definition.recordType()), "筋トレの部位と記録方法を選んでください。");
        } else {
            require(List.of("CARDIO", "WALK", "RUN", "STRETCH", "OTHER").contains(definition.category())
                    && definition.bodyPart() == null && List.of("TIME", "DISTANCE", "STEPS")
                    .contains(definition.recordType()), "運動分類と記録方法を確認してください。");
        }
    }

    /**
     * 全種目とセットを保存前に検証する。
     *
     * @param input
     *     入力した実績
     * @param available
     *     標準種目と本人の独自種目
     * @param today
     *     日本時間の当日
     * @throws WorkoutException
     *     本人が利用できない種目または不正な明細を指定した場合
     */
    public static void validate(WorkoutInput input, Map<Long, ExerciseDefinition> available, LocalDate today) {
        require(input.date() != null && input.date().getYear() >= 1001 && !input.date().isAfter(today),
                "実施日は今日までの日付で入力してください。");
        require(input.memo() == null || input.memo().length() <= 500, "メモは500文字以内で入力してください。");
        require(input.exercises() != null && between(input.exercises().size(), 1, 30),
                "種目を1〜30件入力してください。");
        int total = 0;
        for (var entry : input.exercises()) {
            if (entry == null || entry.exerciseId() == null) {
                throw new WorkoutException("種目を選んでください。");
            }
            var exercise = available.get(entry.exerciseId());
            require(exercise != null, "選択できない種目です。");
            require(between(entry.minutes(), 1, 1440), "時間は1〜1440分で入力してください。");
            total += entry.minutes();
            if (exercise.bodyPart() != null) {
                strength(entry, "WEIGHTED".equals(exercise.recordType()));
            } else {
                activity(entry, exercise.recordType());
            }
        }
        require(total <= 1440, "1回の運動時間は合計1440分以内で入力してください。");
    }

    /**
     * 自重と外部重量を区別し、セットごとの範囲を確認する。
     *
     * @param entry
     *     種目の内容
     * @param weighted
     *     外部重量を使用する種目
     * @throws WorkoutException
     *     必須のセット項目が欠落している場合や範囲外の場合
     */
    private static void strength(ExerciseInput entry, boolean weighted) {
        require(entry.distanceKm() == null && entry.steps() == null && entry.calories() == null
                && entry.calorieSource() == null, "筋トレには距離・歩数・カロリーを指定できません。");
        require(entry.sets() != null && between(entry.sets().size(), 1, 50), "セットを1〜50件入力してください。");
        for (SetInput set : entry.sets()) {
            if (set == null || !between(set.repetitions(), 1, 9999)) {
                throw new WorkoutException("回数は1〜9999回で入力してください。");
            }
            require(set.restSeconds() == null || between(set.restSeconds(), 0, 86400),
                    "インターバルは0〜86400秒で入力してください。");
            if (weighted) {
                require(set.weightKg() != null && set.weightKg().signum() > 0 && decimal(set.weightKg(), 4, 2),
                        "重量は0.01〜9999.99 kgで入力してください。");
            } else {
                require(set.weightKg() == null, "自重種目では重量を指定できません。");
            }
        }
    }

    /**
     * 種目に応じて任意項目とカロリー区分の整合性を検証する。
     *
     * @param entry
     *     種目の内容
     * @param type
     *     マスタの記録方法
     */
    private static void activity(ExerciseInput entry, String type) {
        require(entry.sets() == null || entry.sets().isEmpty(), "筋トレ以外にセットは指定できません。");
        require(entry.distanceKm() == null || (!"TIME".equals(type) && decimal(entry.distanceKm(), 4, 3)),
                "距離に対応する種目で0〜9999.999 kmを指定してください。");
        require(entry.steps() == null || ("STEPS".equals(type) && between(entry.steps(), 0, 999999)),
                "歩数に対応する種目で0〜999999歩を指定してください。");
        if (entry.calories() == null) {
            require(entry.calorieSource() == null, "カロリー区分を選んだ場合は消費量も入力してください。");
        } else {
            require(decimal(entry.calories(), 5, 2) && ("MEASURED".equals(entry.calorieSource())
                    || "ESTIMATED".equals(entry.calorieSource())), "消費量は0〜99999.99 kcalで入力し、実測か推定を選んでください。");
        }
    }

    /**
     * 丸めや桁あふれが生じない非負の値を判定する。
     *
     * @param value
     *     検証値
     * @param digits
     *     整数桁数
     * @param scale
     *     小数桁数
     * @return 指定精度で保存できる場合はtrue
     */
    private static boolean decimal(BigDecimal value, int digits, int scale) {
        return value.signum() >= 0 && value.scale() <= scale && (long) value.precision() - value.scale() <= digits;
    }

    /**
     * 必須の整数を検証する。
     *
     * @param value
     *     検証値
     * @param min
     *     下限
     * @param max
     *     上限
     * @return 範囲内ならtrue
     */
    private static boolean between(Integer value, int min, int max) {
        return value != null && value >= min && value <= max;
    }

    /**
     * 違反時に記録処理を中断する。
     *
     * @param valid
     *     判定結果
     * @param message
     *     利用者への案内
     * @throws WorkoutException
     *     入力が不正な場合
     */
    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new WorkoutException(message);
        }
    }
}
