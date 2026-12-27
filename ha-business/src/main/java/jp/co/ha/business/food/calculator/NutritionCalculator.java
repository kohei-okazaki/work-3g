package jp.co.ha.business.food.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

import jp.co.ha.business.food.dto.NutritionSummary;
import jp.co.ha.business.food.dto.NutritionSummary.Day;
import jp.co.ha.business.food.dto.NutritionSummary.Pfc;
import jp.co.ha.business.food.dto.NutritionSummary.Total;
import jp.co.ha.db.dto.DailyMealCount;
import jp.co.ha.db.dto.DailyNutrientSum;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.NutritionGoal;

/**
 * 登録時の小計から暦日ごとと期間全体の摂取量を独立に計算する。
 *
 * @version 1.0.0
 */
public final class NutritionCalculator {

    /** 目標と比較する収載エネルギー */
    private static final Key ENERGY = new Key("ENERC_KCAL", "kcal");
    /** たんぱく質の総量 */
    private static final Key PROTEIN = new Key("PROT-", "g");
    /** 脂質の総量 */
    private static final Key FAT = new Key("FAT-", "g");
    /** 炭水化物の総量 */
    private static final Key CARBOHYDRATE = new Key("CHOCDF-", "g");

    /** 計算だけを行う。 */
    private NutritionCalculator() {
    }

    /**
     * 単位の異なる成分を加算しないためのキー。
     *
     * @param code
     *     成分コード
     * @param unit
     *     登録時の単位
     * @version 1.0.0
     */
    private record Key(String code, String unit) {
    }

    /**
     * 集計値の表示に使う成分名と桁数。
     *
     * @param name
     *     成分名
     * @param scale
     *     小数桁
     * @version 1.0.0
     */
    private record Label(String name, int scale) {
    }

    /**
     * 食事のない日も含めて日付順に並べ、期間目標は記録日の設定だけを足す。
     *
     * @param from
     *     初日
     * @param to
     *     当日までに限った最終日
     * @param counts
     *     日付・版別の全明細数
     * @param rows
     *     明細に保存した成分の状態別小計
     * @param history
     *     期間初日に有効な行と期間中の変更
     * @param sources
     *     参照版の出典
     * @return 日別・期間全体の集計
     */
    public static NutritionSummary summarize(LocalDate from, LocalDate to, List<DailyMealCount> counts,
            List<DailyNutrientSum> rows, List<NutritionGoal> history, List<FoodVersionInfo> sources) {
        var items = counts.stream().collect(Collectors.groupingBy(DailyMealCount::mealDate,
                Collectors.summingInt(DailyMealCount::itemCount)));
        var byDate = rows.stream().collect(Collectors.groupingBy(DailyNutrientSum::mealDate));
        var goals = new TreeMap<LocalDate, NutritionGoal>();
        history.forEach(goal -> goals.put(goal.effectiveFrom(), goal));
        var labels = labels(rows);
        var days = from.datesUntil(to.plusDays(1)).map(date -> {
            int count = items.getOrDefault(date, 0);
            var totals = totals(labels, byDate.getOrDefault(date, List.of()), count, List.of(date), goals);
            return new Day(date, List.copyOf(totals.values()), balance(totals));
        }).toList();
        var recorded = days.stream().map(Day::date).filter(items::containsKey).toList();
        int count = items.values().stream().mapToInt(Integer::intValue).sum();
        var period = totals(labels, rows, count, recorded, goals);
        return new NutritionSummary(from, to, recorded.size(), List.copyOf(period.values()),
                balance(period), days, sources);
    }

    /**
     * 保存された成分を採用し、履歴のない期間でも主要6成分の状態を返す。
     *
     * @param rows
     *     対象期間の小計
     * @return 日別・期間で同じ順に並べる成分
     */
    private static Map<Key, Label> labels(List<DailyNutrientSum> rows) {
        var labels = new LinkedHashMap<Key, Label>();
        for (var row : rows) {
            labels.putIfAbsent(new Key(row.nutrientCode(), row.unit()),
                    new Label(row.nutrientName(), row.displayScale()));
        }
        labels.putIfAbsent(ENERGY, new Label("エネルギー（摂取カロリー）", 0));
        labels.putIfAbsent(PROTEIN, new Label("たんぱく質", 1));
        labels.putIfAbsent(FAT, new Label("脂質", 1));
        labels.putIfAbsent(CARBOHYDRATE, new Label("炭水化物", 1));
        labels.putIfAbsent(new Key("FIB-", "g"), new Label("食物繊維総量", 1));
        labels.putIfAbsent(new Key("NACL_EQ", "g"), new Label("食塩相当量", 1));
        return labels;
    }

    /**
     * 成分のない旧版や未登録日も他の日と同じ成分で判定する。
     *
     * @param labels
     *     全期間の表示項目
     * @param rows
     *     対象日の状態別小計
     * @param count
     *     全明細数
     * @param dates
     *     日別なら当該日、期間なら記録日
     * @param goals
     *     適用開始日ごとの目標
     * @return 未丸めの合計と比較値
     */
    private static Map<Key, Total> totals(Map<Key, Label> labels, List<DailyNutrientSum> rows, int count,
            List<LocalDate> dates, NavigableMap<LocalDate, NutritionGoal> goals) {
        var groups = rows.stream().collect(Collectors.groupingBy(row -> new Key(row.nutrientCode(), row.unit())));
        var totals = new LinkedHashMap<Key, Total>();
        labels.forEach((key, label) -> totals.put(key, sum(key, label, groups.getOrDefault(key, List.of()),
                count, dates.size(), target(key, dates, goals))));
        return totals;
    }

    /**
     * 既知分だけの小計は保持し、欠損がある場合は平均・比較を行わない。
     *
     * @param key
     *     成分と単位
     * @param label
     *     表示名と表示桁
     * @param rows
     *     同じ成分と単位の小計
     * @param count
     *     全明細数
     * @param days
     *     平均の分母
     * @param goal
     *     対象日の目標合計。未設定時はnull
     * @return 成分別の集計
     */
    private static Total sum(Key key, Label label, List<DailyNutrientSum> rows, int count, int days, BigDecimal goal) {
        var flags = new LinkedHashSet<String>();
        var amount = BigDecimal.ZERO;
        int known = 0;
        int present = 0;
        for (var row : rows) {
            present += row.itemCount();
            if (row.amount() != null) {
                known += row.itemCount();
                amount = amount.add(row.amount());
            }
            if (!"VALUE".equals(row.valueStatus()) && !"ZERO".equals(row.valueStatus())) {
                flags.add(row.valueStatus());
            }
        }
        if (present < count) {
            flags.add("MISSING");
        }
        String status = count == 0 ? "NO_RECORD" : known == 0 ? "UNKNOWN" : known < count ? "PARTIAL" : "COMPLETE";
        boolean complete = "COMPLETE".equals(status);
        boolean comparable = complete && goal != null && goal.signum() > 0;
        return new Total(key.code(), label.name(), key.unit(), label.scale(), known == 0 ? null : amount, status,
                known, count, List.copyOf(flags),
                complete ? amount.divide(BigDecimal.valueOf(days), label.scale(), RoundingMode.HALF_UP) : null,
                goal, comparable ? amount.subtract(goal).setScale(label.scale(), RoundingMode.HALF_UP) : null,
                comparable ? percent(amount, goal) : null);
    }

    /**
     * 各日の最新設定を対象とし、一日でも未設定なら成分単位で期間比較を中止する。
     *
     * @param key
     *     成分と単位
     * @param dates
     *     目標を適用する日
     * @param goals
     *     期間に関係する履歴
     * @return 目標合計。対象日なし、設定なし、比較対象外の場合はnull
     */
    private static BigDecimal target(Key key, List<LocalDate> dates, NavigableMap<LocalDate, NutritionGoal> goals) {
        BigDecimal sum = null;
        for (var date : dates) {
            var entry = goals.floorEntry(date);
            if (entry == null) {
                return null;
            }
            var row = entry.getValue();
            var value = key.equals(ENERGY) ? row.energyKcal() : key.equals(PROTEIN) ? row.proteinG()
                    : key.equals(FAT) ? row.fatG() : key.equals(CARBOHYDRATE) ? row.carbohydrateG() : null;
            if (value == null) {
                return null;
            }
            sum = sum == null ? value : sum.add(value);
        }
        return sum;
    }

    /**
     * PFCの各合計から構成比を計算する。成分表の収載エネルギーには依存しない。
     *
     * @param totals
     *     同じ期間の成分別集計
     * @return 各比率または算出できない理由
     */
    private static Pfc balance(Map<Key, Total> totals) {
        if (totals.get(PROTEIN).itemCount() == 0) {
            return new Pfc(null, null, null, "NO_RECORD");
        }
        if (List.of(PROTEIN, FAT, CARBOHYDRATE).stream().anyMatch(key -> !"COMPLETE".equals(totals.get(key).status()))) {
            return new Pfc(null, null, null, "INCOMPLETE");
        }
        var protein = totals.get(PROTEIN).total().multiply(BigDecimal.valueOf(4));
        var fat = totals.get(FAT).total().multiply(BigDecimal.valueOf(9));
        var carbohydrate = totals.get(CARBOHYDRATE).total().multiply(BigDecimal.valueOf(4));
        var energy = protein.add(fat).add(carbohydrate);
        if (energy.signum() == 0) {
            return new Pfc(null, null, null, "ZERO_ENERGY");
        }
        return new Pfc(percent(protein, energy), percent(fat, energy), percent(carbohydrate, energy), null);
    }

    /**
     * 表示直前の除算でだけ四捨五入する。
     *
     * @param value
     *     分子
     * @param denominator
     *     正の分母
     * @return 小数1桁の百分率
     */
    private static BigDecimal percent(BigDecimal value, BigDecimal denominator) {
        return value.movePointRight(2).divide(denominator, 1, RoundingMode.HALF_UP);
    }
}
