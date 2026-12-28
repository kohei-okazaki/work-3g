package jp.co.ha.db.condition;

import java.time.LocalDateTime;
import java.util.Objects;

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

    /**
     * BETWEENに必要な両端を確認する。逆転した期間は従来のSQLで0件となる。
     *
     * @param seqUserId
     *     ユーザID。期間別の件数取得では未指定時に該当なしとなる
     * @param from
     *     開始日時
     * @param to
     *     終了日時
     */
    public HealthInfoPeriodCondition {
        Objects.requireNonNull(from, "開始日時は必須です");
        Objects.requireNonNull(to, "終了日時は必須です");
    }
}
