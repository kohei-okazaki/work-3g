package jp.co.ha.db.dto;

import java.time.LocalDate;

/**
 * 明細数と独立して食数と変更を照合するための食事の見出し。
 *
 * @param mealId
 *     食事ID
 * @param mealDate
 *     食事日
 * @param revision
 *     更新世代
 * @version 1.0.0
 */
public record AnalysisMeal(long mealId, LocalDate mealDate, long revision) {

    @Override
    public String toString() {
        return "AnalysisMeal";
    }
}
