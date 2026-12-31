package jp.co.ha.business.aihealth.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Goal;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.IntakeStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Metric;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Nutrient;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 専用集計から許可した数値と判定だけを取り出し、送信と回答照合で同じ根拠を使う。
 *
 * @param period
 *     期間の日数
 * @param coverage
 *     健康情報の記録状況
 * @param body
 *     測定できた体組成
 * @param goals
 *     比較できた健康目標
 * @param exercise
 *     運動・筋トレ
 * @param nutrition
 *     食事と比較できた栄養成分
 * @param insufficientData
 *     推定を禁じる不足分野
 * @version 1.0.0
 */
public record AiHealthFacts(int period, @Ignore List<String> coverage, @Ignore List<String> body,
        @Ignore List<String> goals, @Ignore List<String> exercise, @Ignore List<String> nutrition,
        @Ignore List<String> insufficientData) {

    /** 送信後の照合条件を固定する。 */
    public AiHealthFacts {
        coverage = List.copyOf(coverage);
        body = List.copyOf(body);
        goals = List.copyOf(goals);
        exercise = List.copyOf(exercise);
        nutrition = List.copyOf(nutrition);
        insufficientData = List.copyOf(insufficientData);
    }

    @Override
    public String toString() {
        return "AiHealthFacts[redacted]";
    }

    /**
     * 指標別の記録状況から回答可能な分野を確定する。日付、内部識別値、自由入力は受け取らない。
     *
     * @param input
     *     今回の集計
     * @return 送信対象。分析できる健康情報がなければnull
     */
    static AiHealthFacts from(AiHealthAnalysisInput input) {
        if (input == null || input.period() != 7 && input.period() != 30 || input.coverage() == null
                || input.coverage().health() == null || input.body() == null) {
            return null;
        }
        int days = input.coverage().health().days();
        if (days <= 0 || days > input.period()) {
            return null;
        }
        var coverage = List.of(input.period() + "日間のうち" + days + "日、健康情報を記録しました。");
        var missing = new ArrayList<String>();
        var body = new ArrayList<String>();
        var metrics = input.body();
        measurement(body, metrics.weightKg(), "体重", "kg");
        measurement(body, metrics.bmi(), "BMI", "");
        measurement(body, metrics.bodyFatPct(), "体脂肪率", "%");
        measurement(body, metrics.muscleKg(), "筋肉量", "kg");
        measurement(body, metrics.waistCm(), "腹囲", "cm");
        if (body.isEmpty()) {
            return null;
        }
        if (body.size() < 5) {
            missing.add("体組成の一部");
        }
        if (days == 1) {
            missing.add("期間内の推移");
        }
        var goals = new ArrayList<String>();
        if (input.goals() != null) {
            goal(goals, input.goals().weightKg(), "体重");
            goal(goals, input.goals().bodyFatPct(), "体脂肪率");
            goal(goals, input.goals().muscleKg(), "筋肉量");
            goal(goals, input.goals().waistCm(), "腹囲");
        }
        if (goals.isEmpty()) {
            missing.add("健康目標");
        }
        return new AiHealthFacts(input.period(), coverage, body, goals, workouts(input, missing),
                meals(input, missing), missing);
    }

    /**
     * 最終日の欠測は平均として明示し、単日の記録から推移を作らない。
     *
     * @param facts
     *     体組成の文
     * @param metric
     *     集計指標
     * @param label
     *     指標名
     * @param unit
     *     単位
     */
    private static void measurement(List<String> facts, Metric metric, String label, String unit) {
        if (metric == null || metric.days() == 0) {
            return;
        }
        String value = metric.latest() == null ? "平均" + number(metric.average()) : "直近" + number(metric.latest());
        String change = metric.days() > 1 && metric.change() != null
                ? "、期間内" + delta(metric.change(), unit.equals("%") ? "ポイント" : unit) : "";
        String previous = metric.averageChange() == null ? ""
                : "、前期間との平均差" + signed(metric.averageChange()) + (unit.equals("%") ? "ポイント" : unit);
        facts.add(label + "は" + value + unit + change + previous + "です。");
    }

    /**
     * 減量と増量の判定は集計側の結果を使う。
     *
     * @param facts
     *     健康目標の文
     * @param goal
     *     設定と判定
     * @param label
     *     目標の項目名
     */
    private static void goal(List<String> facts, Goal goal, String label) {
        if (goal != null && goal.achieved() != null) {
            String progress = goal.progressPct() == null ? "" : "（進捗" + number(goal.progressPct()) + "%）";
            facts.add(label + "の目標は" + (goal.achieved() ? "達成" : "未達成") + progress + "です。");
        }
    }

    /**
     * 運動回数と筋トレを分け、外部重量のない記録を補完しない。
     *
     * @param input
     *     今回の集計
     * @param missing
     *     不足分野
     * @return 運動実績
     */
    private static List<String> workouts(AiHealthAnalysisInput input, List<String> missing) {
        var exercise = input.exercise();
        if (exercise == null || input.coverage().exercise().days() == 0) {
            missing.add("運動");
            return List.of();
        }
        var facts = new ArrayList<String>();
        var totals = exercise.totals();
        facts.add("運動は" + input.coverage().exercise().days() + "日、" + totals.sessions() + "回で計"
                + totals.minutes() + "分です。");
        if (exercise.change() != null) {
            facts.add("運動時間は前期間比で" + delta(BigDecimal.valueOf(exercise.change().minutes()), "分") + "です。");
        }
        if (totals.strengthSessions() > 0) {
            facts.add("筋トレは" + totals.strengthSessions() + "回、" + totals.sets() + "セット、反復計"
                    + totals.repetitions() + "回です。");
            if (totals.maxWeightKg() != null) {
                facts.add("最大外部重量は" + number(totals.maxWeightKg()) + "kg、負荷量は"
                        + number(totals.volumeKgReps()) + "kg・回です。");
            }
        }
        return facts;
    }

    /**
     * 食数は成分の欠測と分けて扱い、PFCの算出不可を明示する。
     *
     * @param input
     *     今回の集計
     * @param missing
     *     不足分野
     * @return 食事記録・栄養摂取の事実
     */
    private static List<String> meals(AiHealthAnalysisInput input, List<String> missing) {
        var nutrition = input.nutrition();
        if (nutrition == null || nutrition.meals() == 0 || input.coverage().meals().days() == 0) {
            missing.add("食事");
            return List.of();
        }
        var facts = new ArrayList<String>();
        facts.add("食事の記録は" + input.coverage().meals().days() + "日、" + nutrition.meals() + "食です。");
        nutrient(facts, nutrition.energyKcal(), "摂取エネルギー", "kcal");
        nutrient(facts, nutrition.proteinG(), "たんぱく質", "g");
        nutrient(facts, nutrition.fatG(), "脂質", "g");
        nutrient(facts, nutrition.carbohydrateG(), "炭水化物", "g");
        nutrient(facts, nutrition.fiberG(), "食物繊維", "g");
        nutrient(facts, nutrition.saltG(), "食塩相当量", "g");
        if (facts.size() < 7) {
            missing.add("栄養成分の一部");
        }
        var pfc = nutrition.pfc();
        if (pfc.reason() == null) {
            facts.add("PFC比率は順に" + number(pfc.proteinPct()) + "%、" + number(pfc.fatPct()) + "%、"
                    + number(pfc.carbohydratePct()) + "%です。");
        } else {
            missing.add("PFC比率");
        }
        return facts;
    }

    /**
     * 完全な記録日平均だけを提示し、目標比較では丸め前の判定を優先する。
     *
     * @param facts
     *     食事と栄養の文
     * @param nutrient
     *     栄養成分
     * @param label
     *     成分名
     * @param unit
     *     成分の単位
     */
    private static void nutrient(List<String> facts, Nutrient nutrient, String label, String unit) {
        if (nutrient.status() != IntakeStatus.COMPLETE) {
            return;
        }
        var target = nutrient.target();
        String comparison = target == null ? "" : switch (target.comparison()) {
        case BELOW -> "、目標未満";
        case EQUAL -> "、目標と一致";
        case ABOVE -> "、目標超過";
        case null -> "";
        };
        String note = nutrient.flags().isEmpty() ? "" : "（推定を含む）";
        facts.add(label + "は記録日平均" + number(nutrient.average()) + unit + note + comparison + "です。");
    }

    /**
     * 正負を言葉で区別する。
     *
     * @param value
     *     変化量
     * @param unit
     *     単位
     * @return 変化の説明
     */
    private static String delta(BigDecimal value, String unit) {
        return value.signum() == 0 ? "変化なし" : number(value.abs()) + unit + (value.signum() > 0 ? "増" : "減");
    }

    /**
     * 差分の符号を省略しない。
     *
     * @param value
     *     比較値
     * @return 符号付きの差
     */
    private static String signed(BigDecimal value) {
        return (value.signum() > 0 ? "+" : "") + number(value);
    }

    /**
     * 桁数と小数点位置を限定し、指数や過大なゼロ埋めを送信しない。
     *
     * @param value
     *     集計値
     * @return 十進表記
     * @throws IllegalArgumentException
     *     表現できない集計値の場合
     */
    private static String number(BigDecimal value) {
        if (value == null || value.precision() > 24 || value.scale() < 0 || value.scale() > 12) {
            throw new IllegalArgumentException("集計値の桁数を確認してください");
        }
        return value.stripTrailingZeros().toPlainString();
    }
}
