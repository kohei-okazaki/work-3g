package jp.co.ha.dashboard.food.form;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.service.MealService;

/**
 * 別タブの検索と混ざらないよう、画面間で栄養管理の表示条件だけを引き継ぐ。
 *
 * @param period
 *     日・週・月
 * @param date
 *     期間の起点日
 * @version 1.0.0
 */
public record NutritionPeriod(Period period, LocalDate date) {

    /**
     * 期間と日付の組だけを受け付け、不正な復帰先は引き継がない。
     *
     * @param value
     *     画面間で引き継いだ表示条件
     * @return 表示条件。未指定または不正ならnull
     */
    public static NutritionPeriod parse(String value) {
        if (value == null || !value.matches("(DAY|WEEK|MONTH):[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            return null;
        }
        var parts = value.split(":");
        try {
            var date = LocalDate.parse(parts[1]);
            return MealService.validDate(date) ? new NutritionPeriod(Period.valueOf(parts[0]), date) : null;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * 食事日と起点日を独立に保持する。
     *
     * @return 画面間の引継ぎ値
     */
    public String value() {
        return period + ":" + date;
    }

    /**
     * 外部の遷移先を指定できないよう固定パスに表示条件を付ける。
     *
     * @return 再集計する画面の相対パス
     */
    public String path() {
        return "/nutrition?period=" + period + "&date=" + date;
    }
}
