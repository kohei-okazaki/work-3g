package jp.co.ha.business.food.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jp.co.ha.db.dto.FoodVersionInfo;

/**
 * 本人の食事の保存値を集計した期間全体と日別の摂取状況。
 *
 * @param from
 *     期間の初日
 * @param to
 *     当日までに限った最終日
 * @param recordedDays
 *     食事のある日数
 * @param totals
 *     成分別の期間計と目標比較
 * @param pfc
 *     期間の構成比
 * @param days
 *     暦日順の日別推移
 * @param sources
 *     計算に使った版の出典
 * @version 1.0.0
 */
public record NutritionSummary(LocalDate from, LocalDate to, int recordedDays, List<Total> totals, Pfc pfc,
        List<Day> days, List<FoodVersionInfo> sources) {

    /**
     * 期間計、日別の集計、出典を取得時の順で固定する。
     *
     * @param from
     *     期間の初日
     * @param to
     *     当日までに限った最終日
     * @param recordedDays
     *     食事のある日数
     * @param totals
     *     成分別の期間計と目標比較
     * @param pfc
     *     期間の構成比
     * @param days
     *     暦日順の日別推移
     * @param sources
     *     計算に使った版の出典
     */
    public NutritionSummary {
        totals = List.copyOf(totals);
        days = List.copyOf(days);
        sources = List.copyOf(sources);
    }

    /**
     * 集計する暦の単位。
     *
     * @version 1.0.0
     */
    public enum Period {
        /** 指定日 */
        DAY,
        /** 月曜始まりの週 */
        WEEK,
        /** 暦月 */
        MONTH
    }

    /**
     * 同じ成分・単位の未丸めの摂取量と、記録日を基準にした比較結果。
     *
     * @param code
     *     成分コード
     * @param name
     *     成分名
     * @param unit
     *     単位
     * @param scale
     *     表示小数桁
     * @param total
     *     既知分の合計。数値なしはnull
     * @param status
     *     完全・一部・不明・未登録の区分
     * @param knownCount
     *     数値のある明細数
     * @param itemCount
     *     全明細数
     * @param flags
     *     推定・欠損などの状態
     * @param average
     *     記録日平均。欠損時はnull
     * @param goal
     *     対象日の目標合計。未設定を含む場合はnull
     * @param difference
     *     摂取合計から目標を引いた値。比較不可時はnull
     * @param achievementRate
     *     達成率（%）。算出不可時はnull
     * @version 1.0.0
     */
    public record Total(String code, String name, String unit, int scale, BigDecimal total, String status,
            int knownCount, int itemCount, List<String> flags, BigDecimal average, BigDecimal goal,
            BigDecimal difference, BigDecimal achievementRate) {

        /**
         * 成分の推定・欠損状態を集計時の内容で固定する。
         *
         * @param code
         *     成分コード
         * @param name
         *     成分名
         * @param unit
         *     単位
         * @param scale
         *     表示小数桁
         * @param total
         *     既知分の合計。数値なしはnull
         * @param status
         *     完全・一部・不明・未登録の区分
         * @param knownCount
         *     数値のある明細数
         * @param itemCount
         *     全明細数
         * @param flags
         *     推定・欠損などの状態
         * @param average
         *     記録日平均。欠損時はnull
         * @param goal
         *     対象日の目標合計。未設定を含む場合はnull
         * @param difference
         *     摂取合計から目標を引いた値。比較不可時はnull
         * @param achievementRate
         *     達成率（%）。算出不可時はnull
         */
        public Total {
            flags = List.copyOf(flags);
        }

        /**
         * 1食と同じ表示桁・注記を使い、未登録日を区別する。
         *
         * @return 単位と注記付きの摂取量
         */
        public String display() {
            return itemCount == 0 ? "食事未登録" : new MealRecord.Total(code, name, unit, scale,
                    total, status, knownCount, itemCount, flags).display();
        }
    }

    /**
     * 未登録日を含むグラフの1日分。
     *
     * @param date
     *     食事日
     * @param totals
     *     成分別の日計と日目標
     * @param pfc
     *     日別の構成比
     * @version 1.0.0
     */
    public record Day(LocalDate date, List<Total> totals, Pfc pfc) {

        /**
         * 日別合計を集計時の順で固定する。
         *
         * @param date
         *     食事日
         * @param totals
         *     成分別の日計と日目標
         * @param pfc
         *     日別の構成比
         */
        public Day {
            totals = List.copyOf(totals);
        }
    }

    /**
     * PFC換算エネルギーに占める構成比。算出できない場合は3項目ともnull。
     *
     * @param proteinPct
     *     たんぱく質（%）
     * @param fatPct
     *     脂質（%）
     * @param carbohydratePct
     *     炭水化物（%）
     * @param reason
     *     未登録、成分不明、分母ゼロの区分。算出時はnull
     * @version 1.0.0
     */
    public record Pfc(BigDecimal proteinPct, BigDecimal fatPct, BigDecimal carbohydratePct, String reason) {
    }
}
