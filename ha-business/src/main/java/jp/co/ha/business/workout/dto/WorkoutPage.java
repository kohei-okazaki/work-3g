package jp.co.ha.business.workout.dto;

import java.util.List;
import jp.co.ha.db.dto.WorkoutSummary;

/**
 * 本人の実績のページ。
 *
 * @param history
 *     履歴の一覧
 * @param hasNext
 *     次ページの有無
 * @version 1.0.0
 */
public record WorkoutPage(List<WorkoutSummary> history, boolean hasNext) {

    /**
     * 履歴の件数と次ページの有無が食い違わないよう固定する。
     *
     * @param history
     *     履歴の一覧
     * @param hasNext
     *     次ページの有無
     */
    public WorkoutPage {
        history = List.copyOf(history);
    }
}
