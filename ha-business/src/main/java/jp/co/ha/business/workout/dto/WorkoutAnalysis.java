package jp.co.ha.business.workout.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jp.co.ha.db.dto.DailyMeasurement;

/**
 * 期間をそろえた本人の運動実績と体組成。
 *
 * @param weekly
 *     月曜をキーにした週別実績
 * @param monthly
 *     月初をキーにした月別実績
 * @param byPart
 *     部位別の実績数
 * @param strength
 *     種目ごとの集計
 * @param measurements
 *     日別最終測定
 * @param hasWorkouts
 *     運動実績の有無
 * @version 1.0.0
 */
public record WorkoutAnalysis(Map<LocalDate, Totals> weekly, Map<LocalDate, Totals> monthly,
        Map<String, Integer> byPart, List<Strength> strength, List<DailyMeasurement> measurements,
        boolean hasWorkouts) {

    /**
     * 集計値を表示順のまま保存し、元の集合の変更から切り離す。
     *
     * @param weekly
     *     月曜をキーにした週別実績
     * @param monthly
     *     月初をキーにした月別実績
     * @param byPart
     *     部位別の実績数
     * @param strength
     *     種目ごとの集計
     * @param measurements
     *     日別最終測定
     * @param hasWorkouts
     *     運動実績の有無
     */
    public WorkoutAnalysis {
        weekly = Collections.unmodifiableMap(new LinkedHashMap<>(weekly));
        monthly = Collections.unmodifiableMap(new LinkedHashMap<>(monthly));
        byPart = Collections.unmodifiableMap(new LinkedHashMap<>(byPart));
        strength = List.copyOf(strength);
        measurements = List.copyOf(measurements);
    }

    /**
     * 運動全体の時間と筋トレの実績数。
     *
     * @param minutes
     *     延べ分数
     * @param sessions
     *     筋トレを含む実績数
     * @version 1.0.0
     */
    public record Totals(long minutes, int sessions) {
    }

    /**
     * 種目を区別した実績。
     *
     * @param exerciseId
     *     種目ID
     * @param name
     *     種目名
     * @param summary
     *     期間の集計
     * @param daily
     *     日別集計
     * @version 1.0.0
     */
    public record Strength(long exerciseId, String name, Stats summary, Map<LocalDate, Stats> daily) {

        /**
         * 日付順を維持した読み取り専用の集計を持つ。
         *
         * @param exerciseId
         *     種目ID
         * @param name
         *     種目名
         * @param summary
         *     期間の集計
         * @param daily
         *     日別集計
         */
        public Strength {
            daily = Collections.unmodifiableMap(new LinkedHashMap<>(daily));
        }
    }

    /**
     * セット実績を同じ種目内だけで集計した結果。
     *
     * @param weight
     *     最大使用重量。自重は対象外
     * @param repetitions
     *     最多実施回数
     * @param volume
     *     使用重量と回数の積の合計。自重は対象外
     * @param estimate
     *     推定最大挙上重量の最大値。対象セットがなければ未設定
     * @version 1.0.0
     */
    public record Stats(BigDecimal weight, int repetitions, BigDecimal volume, BigDecimal estimate) {
    }
}
