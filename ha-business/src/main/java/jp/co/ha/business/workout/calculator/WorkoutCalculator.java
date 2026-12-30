package jp.co.ha.business.workout.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;
import jp.co.ha.business.workout.dto.WorkoutAnalysis;
import jp.co.ha.business.workout.dto.WorkoutAnalysis.Stats;
import jp.co.ha.business.workout.dto.WorkoutAnalysis.Strength;
import jp.co.ha.business.workout.dto.WorkoutAnalysis.Totals;
import jp.co.ha.business.workout.dto.WorkoutTotals;
import jp.co.ha.db.dto.DailyMeasurement;
import jp.co.ha.db.dto.WorkoutLine;

/**
 * セット単位の明細から、時間と実績数の重複を除き同一種目内の負荷量を求める。
 *
 * @version 1.0.0
 */
public final class WorkoutCalculator {

    /** 計算処理は状態を共有しない。 */
    private WorkoutCalculator() {
    }

    /**
     * Epley 式を外部重量のある2〜10回のセットに限定して小数1桁に丸める。
     *
     * @param weight
     *     外部重量（kg）。自重ならnull
     * @param repetitions
     *     回数
     * @return 推定値。対象外ならnull
     */
    public static BigDecimal estimate(BigDecimal weight, int repetitions) {
        if (weight == null || repetitions < 2 || repetitions > 10) {
            return null;
        }
        return weight.multiply(BigDecimal.valueOf(30L + repetitions))
                .divide(BigDecimal.valueOf(30), 1, RoundingMode.HALF_UP);
    }

    /**
     * 実績のない週と月も含め、期間にかかる集計を作成する。
     *
     * @param from
     *     初日
     * @param to
     *     末日
     * @param rows
     *     本人の期間内の実施明細
     * @param measurements
     *     同じ期間の測定値
     * @return 集計結果
     */
    public static WorkoutAnalysis analyze(LocalDate from, LocalDate to, List<WorkoutLine> rows,
            List<DailyMeasurement> measurements) {
        Map<LocalDate, Totals> weeks = new TreeMap<>();
        Map<LocalDate, Totals> months = new TreeMap<>();
        Map<String, Integer> parts = new LinkedHashMap<>();
        for (var date = from; !date.isAfter(to); date = date.plusDays(1)) {
            weeks.putIfAbsent(monday(date), new Totals(0, 0));
            months.putIfAbsent(date.withDayOfMonth(1), new Totals(0, 0));
        }
        HashSet<Long> counted = new HashSet<>();
        Map<String, HashSet<Long>> partSessions = new LinkedHashMap<>();
        for (var row : rows) {
            if (!countsDuration(row)) {
                continue;
            }
            int sessions = 0;
            if (row.bodyPart() != null) {
                sessions = counted.add(row.workoutId()) ? 1 : 0;
                partSessions.computeIfAbsent(row.bodyPart(), part -> new HashSet<>()).add(row.workoutId());
            }
            var totals = new Totals(row.minutes(), sessions);
            weeks.merge(monday(row.date()), totals, WorkoutCalculator::sum);
            months.merge(row.date().withDayOfMonth(1), totals, WorkoutCalculator::sum);
        }
        partSessions.forEach((part, ids) -> parts.put(part, ids.size()));
        var groups = rows.stream().filter(row -> row.setNo() != null).collect(
                Collectors.groupingBy(WorkoutLine::exerciseId, LinkedHashMap::new, Collectors.toList()));
        var strength = groups.values().stream().map(WorkoutCalculator::strength).toList();
        return new WorkoutAnalysis(weeks, months, parts, strength, measurements, !rows.isEmpty());
    }

    /**
     * 指定範囲の明細を暦週・暦月に分割せず、実績・種目・セットごとに集計する。
     *
     * @param rows
     *     対象期間の実施種目とセット
     * @return 実施量。記録がない場合はnull
     */
    public static WorkoutTotals summarize(List<WorkoutLine> rows) {
        if (rows.isEmpty()) {
            return null;
        }
        var sessions = new HashSet<Long>();
        var strength = new HashSet<Long>();
        long minutes = 0;
        long sets = 0;
        long repetitions = 0;
        BigDecimal maximum = null;
        BigDecimal volume = null;
        for (var row : rows) {
            sessions.add(row.workoutId());
            if (countsDuration(row)) {
                minutes += row.minutes();
            }
            if (row.setNo() == null) {
                continue;
            }
            strength.add(row.workoutId());
            sets++;
            repetitions += row.repetitions();
            if (row.weightKg() != null) {
                maximum = maximum == null ? row.weightKg() : maximum.max(row.weightKg());
                volume = volume == null ? volumeOf(row) : volume.add(volumeOf(row));
            }
        }
        return new WorkoutTotals(sessions.size(), minutes, strength.size(), sets, repetitions,
                maximum == null ? null : maximum.setScale(2), volume == null ? null : volume.setScale(2));
    }

    /**
     * セットとの結合で重複した種目の時間を一度だけ数える。
     *
     * @param row
     *     実績明細
     * @return セットなしまたは先頭セットならtrue
     */
    private static boolean countsDuration(WorkoutLine row) {
        return row.setNo() == null || row.setNo() == 1;
    }

    /**
     * 外部重量のある1セットの負荷量を求める。
     *
     * @param row
     *     外部重量を記録したセット
     * @return 重量と反復回数の積
     */
    private static BigDecimal volumeOf(WorkoutLine row) {
        return row.weightKg().multiply(BigDecimal.valueOf(row.repetitions()));
    }

    /**
     * 年をまたいでも同じ週にまとめる。
     *
     * @param date
     *     実施日
     * @return 週の月曜日
     */
    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /**
     * 実績の時間と筋トレ回数を合算する。
     *
     * @param left
     *     累計
     * @param right
     *     加算分
     * @return 合計
     */
    private static Totals sum(Totals left, Totals right) {
        return new Totals(left.minutes() + right.minutes(), left.sessions() + right.sessions());
    }

    /**
     * 器具を含む種目別に期間全体と日ごとの値を返す。
     *
     * @param rows
     *     同じ種目の全セット
     * @return 種目の実績
     */
    private static Strength strength(List<WorkoutLine> rows) {
        var first = rows.getFirst();
        Map<LocalDate, Stats> daily = new TreeMap<>();
        rows.stream().collect(Collectors.groupingBy(WorkoutLine::date))
                .forEach((date, entries) -> daily.put(date, stats(entries)));
        return new Strength(first.exerciseId(), first.name(), stats(rows), daily);
    }

    /**
     * 自重の使用重量・ボリューム・推定値は未設定のままとする。
     *
     * @param rows
     *     同一種目の1セット以上の実績
     * @return 最大重量、回数、ボリューム、最大推定値
     */
    private static Stats stats(List<WorkoutLine> rows) {
        int maximum = rows.stream().mapToInt(WorkoutLine::repetitions).max().orElseThrow();
        if (rows.getFirst().weightKg() == null) {
            return new Stats(null, maximum, null, null);
        }
        var weight = rows.stream().map(WorkoutLine::weightKg).max(BigDecimal::compareTo).orElseThrow();
        var volume = rows.stream().map(WorkoutCalculator::volumeOf)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var estimated = rows.stream().map(row -> estimate(row.weightKg(), row.repetitions()))
                .filter(Objects::nonNull).max(BigDecimal::compareTo).orElse(null);
        return new Stats(weight, maximum, volume, estimated);
    }
}
