package jp.co.ha.db.condition;

import java.time.LocalDateTime;

/**
 * 健康情報の登録日時による検索範囲。両端を含み、利用者の省略は期間一覧だけで許可する。
 *
 * @param seqUserId
 *     ユーザID。期間別の件数取得では未指定時に該当なしとなる
 * @param from
 *     開始日時
 * @param to
 *     終了日時
 * @version 1.0.0
 */
public record HealthInfoPeriodCondition(Long seqUserId, LocalDateTime from, LocalDateTime to) {
}
