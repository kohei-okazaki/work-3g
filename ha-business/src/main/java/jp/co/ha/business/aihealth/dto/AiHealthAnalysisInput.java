package jp.co.ha.business.aihealth.dto;

import java.math.BigDecimal;
import java.util.List;

import jp.co.ha.business.workout.dto.WorkoutTotals;

/**
 * 日付・識別子・自由記述を持たない、手動と定期で共通の送信対象。
 *
 * @param period
 *     対象と前期間それぞれの日数（7または30）
 * @param coverage
 *     記録状況と健康目標の時点
 * @param body
 *     日別最終記録から求めた統計
 * @param goals
 *     有効な健康目標。比較対象外はnull
 * @param exercise
 *     運動の実績。記録なしはnull
 * @param nutrition
 *     成分別の集計状況と摂取目標
 * @version 1.0.0
 */
public record AiHealthAnalysisInput(int period, Coverage coverage, Body body, Goals goals, Exercise exercise,
        Nutrition nutrition) {

    @Override
    public String toString() {
        return "AiHealthAnalysisInput";
    }

    /**
     * 分野ごとの記録状況。未記録は実績のゼロと区別する。
     *
     * @param health
     *     健康情報
     * @param exercise
     *     運動
     * @param meals
     *     食事
     * @param goalTiming
     *     健康目標の適用可否と最終測定との前後関係
     * @version 1.0.0
     */
    public record Coverage(Records health, Records exercise, Records meals, GoalTiming goalTiming) {

        @Override
        public String toString() {
            return "Coverage";
        }
    }

    /**
     * 分野ごとに日付の重複を除いた記録状況。
     *
     * @param days
     *     記録日数。0は未記録
     * @param ratePct
     *     記録率（%、小数1桁）
     * @param previousDays
     *     前期間の記録日数
     * @param daysChange
     *     前期間に対する日数差。どちらかに記録がなければnull
     * @version 1.0.0
     */
    public record Records(int days, BigDecimal ratePct, int previousDays, Integer daysChange) {

        @Override
        public String toString() {
            return "Records";
        }
    }

    /**
     * 現在の有効な健康目標を今回の測定と比較できる時点かを示す。
     *
     * @version 1.0.0
     */
    public enum GoalTiming {
        /** 有効な設定なし */
        NOT_SET,
        /** 期間末より後の登録・更新、または日時不明 */
        AFTER_PERIOD,
        /** 期間内だが最終測定より後の設定 */
        AFTER_MEASUREMENT,
        /** 最終測定時点で設定済み */
        ACTIVE
    }

    /**
     * 健康指標ごとの集計。各測定値と差は小数3桁。
     *
     * @param weightKg
     *     体重（kg）
     * @param bmi
     *     BMI（kg/m²）
     * @param bodyFatPct
     *     体脂肪率（%、差はポイント）
     * @param muscleKg
     *     筋肉量（kg）
     * @param waistCm
     *     腹囲（cm）
     * @version 1.0.0
     */
    public record Body(Metric weightKg, Metric bmi, Metric bodyFatPct, Metric muscleKg, Metric waistCm) {

        @Override
        public String toString() {
            return "Body";
        }
    }

    /**
     * 一つの指標の測定状況と集計可能な統計。
     *
     * @param status
     *     期間内の測定状況と不足理由
     * @param days
     *     値のある日数。0なら集計対象外
     * @param previousDays
     *     前期間に値のある日数
     * @param latest
     *     最終記録日の値。欠測はnull
     * @param average
     *     有効日平均。値がなければnull
     * @param change
     *     最後と最初の有効値の差。2日未満はnull
     * @param averageChange
     *     前期間平均との差。片方が空ならnull
     * @param maximum
     *     最大値。体重以外はnull
     * @param minimum
     *     最小値。体重以外はnull
     * @version 1.0.0
     */
    public record Metric(MeasurementStatus status, int days, int previousDays, BigDecimal latest,
            BigDecimal average, BigDecimal change, BigDecimal averageChange, BigDecimal maximum, BigDecimal minimum) {

        @Override
        public String toString() {
            return "Metric";
        }
    }

    /**
     * 指標ごとに判断できる内容を示す。前期間比較の可否には両期間の有効日数を使う。
     *
     * @version 1.0.0
     */
    public enum MeasurementStatus {
        /** 測定なし */
        NO_RECORD,
        /** 以前の測定はあるが最終記録日が欠測 */
        MISSING_LATEST,
        /** 最終記録日のみで変化量なし */
        SINGLE_DAY,
        /** 最終記録日を含む複数日の測定あり */
        AVAILABLE
    }

    /**
     * 設定のある項目だけを比較する健康目標。
     *
     * @param weightKg
     *     体重（kg）。未設定はnull
     * @param bodyFatPct
     *     体脂肪率（%）。未設定はnull
     * @param muscleKg
     *     筋肉量（kg）。未設定はnull
     * @param waistCm
     *     腹囲（cm）。未設定はnull
     * @version 1.0.0
     */
    public record Goals(Goal weightKg, Goal bodyFatPct, Goal muscleKg, Goal waistCm) {

        @Override
        public String toString() {
            return "Goals";
        }
    }

    /**
     * 基準からの増減方向を考慮した目標評価。
     *
     * @param target
     *     目標値
     * @param baseline
     *     設定時の基準値。未測定はnull
     * @param difference
     *     目標値から最新値を引いた差。最新値なしはnull
     * @param achieved
     *     達成有無。最新値なしはnull
     * @param progressPct
     *     進捗率（%）。基準・最新値なし、または基準と目標が同じならnull
     * @version 1.0.0
     */
    public record Goal(BigDecimal target, BigDecimal baseline, BigDecimal difference, Boolean achieved,
            BigDecimal progressPct) {

        @Override
        public String toString() {
            return "Goal";
        }
    }

    /**
     * 日付を暦週に広げずに集計した運動と筋トレ。
     *
     * @param totals
     *     対象期間の実績
     * @param change
     *     対象期間から前期間を引いた差。前期間未記録はnull
     * @version 1.0.0
     */
    public record Exercise(WorkoutTotals totals, WorkoutTotals change) {

        @Override
        public String toString() {
            return "Exercise";
        }
    }

    /**
     * 食数、保存値から集計した主要6成分とPFC。
     *
     * @param meals
     *     食事回数。0は未記録
     * @param mealsChange
     *     前期間との差。どちらかが未記録ならnull
     * @param energyKcal
     *     摂取エネルギー（kcal）
     * @param proteinG
     *     たんぱく質（g）
     * @param fatG
     *     脂質（g）
     * @param carbohydrateG
     *     炭水化物（g）
     * @param fiberG
     *     食物繊維総量（g）
     * @param saltG
     *     食塩相当量（g）
     * @param pfc
     *     エネルギー構成比と算出不可の理由
     * @version 1.0.0
     */
    public record Nutrition(int meals, Integer mealsChange, Nutrient energyKcal, Nutrient proteinG,
            Nutrient fatG, Nutrient carbohydrateG, Nutrient fiberG, Nutrient saltG, Pfc pfc) {

        @Override
        public String toString() {
            return "Nutrition";
        }
    }

    /**
     * 保存された表示桁で丸めた摂取量。不完全な合計は外部に渡さない。
     *
     * @param status
     *     集計状況
     * @param previousStatus
     *     前期間の集計状況
     * @param knownCount
     *     数値がある明細数
     * @param itemCount
     *     全明細数
     * @param flags
     *     推定や欠測の区分
     * @param total
     *     完全な場合だけの合計
     * @param average
     *     完全な場合だけの記録日平均
     * @param averageChange
     *     両期間が完全な場合だけの記録日平均との差
     * @param target
     *     期間中に適用される摂取目標。設定なしはnull
     * @version 1.0.0
     */
    public record Nutrient(IntakeStatus status, IntakeStatus previousStatus, int knownCount, int itemCount,
            List<Flag> flags, BigDecimal total, BigDecimal average, BigDecimal averageChange, Target target) {

        /** 区分の変更による集計後の書き換えを防ぐ。 */
        public Nutrient {
            flags = List.copyOf(flags);
        }

        @Override
        public String toString() {
            return "Nutrient";
        }
    }

    /**
     * 保存済みの明細に対する数値の充足状況。
     *
     * @version 1.0.0
     */
    public enum IntakeStatus {
        /** 食事未登録 */
        NO_RECORD,
        /** 全量不明 */
        UNKNOWN,
        /** 一部のみ集計可能 */
        PARTIAL,
        /** 全量が数値 */
        COMPLETE
    }

    /**
     * 成分の保存状態のうち注記が必要なもの。
     *
     * @version 1.0.0
     */
    public enum Flag {
        /** 推定値 */
        ESTIMATED,
        /** 推定ゼロ */
        ESTIMATED_ZERO,
        /** 微量 */
        TRACE,
        /** 推定微量 */
        ESTIMATED_TRACE,
        /** 未測定 */
        UNMEASURED,
        /** 基準なし */
        NO_STANDARD,
        /** 欠損 */
        MISSING
    }

    /**
     * 適用日の変更や解除を反映した栄養摂取目標。
     *
     * @param days
     *     期間内で設定がある日数
     * @param recordedDays
     *     設定がある食事記録日数
     * @param endDaily
     *     末日の日目標。解除済みはnull
     * @param total
     *     全記録日に設定がある場合の目標合計。それ以外はnull
     * @param difference
     *     摂取合計から目標合計を引いた差。比較不可はnull
     * @param achievementPct
     *     達成率（%、小数1桁）。比較不可はnull
     * @param comparison
     *     丸め前の比較結果。比較不可はnull
     * @version 1.0.0
     */
    public record Target(int days, int recordedDays, BigDecimal endDaily, BigDecimal total,
            BigDecimal difference, BigDecimal achievementPct, Comparison comparison) {

        @Override
        public String toString() {
            return "Target";
        }
    }

    /**
     * 栄養目標に対する量の比較。
     *
     * @version 1.0.0
     */
    public enum Comparison {
        /** 目標未満 */
        BELOW,
        /** 目標と一致 */
        EQUAL,
        /** 目標超過 */
        ABOVE
    }

    /**
     * たんぱく質・脂質・炭水化物のエネルギー構成比（%、小数1桁）。
     *
     * @param proteinPct
     *     たんぱく質。算出不可はnull
     * @param fatPct
     *     脂質。算出不可はnull
     * @param carbohydratePct
     *     炭水化物。算出不可はnull
     * @param reason
     *     算出不可の理由。算出できた場合はnull
     * @version 1.0.0
     */
    public record Pfc(BigDecimal proteinPct, BigDecimal fatPct, BigDecimal carbohydratePct, PfcReason reason) {

        @Override
        public String toString() {
            return "Pfc";
        }
    }

    /**
     * PFCの算出に必要なデータの不足理由。
     *
     * @version 1.0.0
     */
    public enum PfcReason {
        /** 食事未登録 */
        NO_RECORD,
        /** 一つ以上の成分が不完全 */
        INCOMPLETE,
        /** 分母が0 */
        ZERO_ENERGY
    }
}
