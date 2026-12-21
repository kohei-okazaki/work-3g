package jp.co.ha.business.top.service;

import java.time.LocalDateTime;
import java.util.List;

import jp.co.ha.db.dto.CompositeMonthlyRegData;

/**
 * 利用者と健康情報の登録件数集計。
 *
 * @version 1.0.0
 */
public interface RegistrationSummaryService {

    /**
     * ダッシュボード利用者の登録件数を日別に集計する。
     *
     * @param from
     *     集計開始日時
     * @param to
     *     集計終了日時
     * @return 対象期間の日別登録件数
     */
    List<CompositeMonthlyRegData> dashboardUserRegistrations(LocalDateTime from, LocalDateTime to);

    /**
     * 健康情報の登録件数を日別に集計する。
     *
     * @param from
     *     集計開始日時
     * @param to
     *     集計終了日時
     * @return 対象期間の日別登録件数
     */
    List<CompositeMonthlyRegData> healthInfoRegistrations(LocalDateTime from, LocalDateTime to);
}
