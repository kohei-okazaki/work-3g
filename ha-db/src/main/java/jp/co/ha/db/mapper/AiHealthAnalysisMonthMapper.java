package jp.co.ha.db.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.AiHealthAnalysisMonth;

/**
 * 全体の月次予算と照合状態を管理する。
 *
 * @version 1.0.0
 */
public interface AiHealthAnalysisMonthMapper {

    /**
     * 照合した月初残高を登録する。既存月を上書きしない。
     *
     * @param month
     *     照合した当月の利用枠
     * @return 処理件数
     */
    int insert(AiHealthAnalysisMonth month);

    /**
     * 照合・料金版切り替え用に元の月次枠をロックする。
     *
     * @param usageMonth
     *     利用月初日
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisMonth lock(@Param("usageMonth") LocalDate usageMonth);

    /**
     * 照合後に予算・適用版を切り替える。既存の予約と精算額は維持する。
     *
     * @param usageMonth
     *     利用月初日
     * @param expectedVersion
     *     照合前の料金版
     * @param priceVersion
     *     受付時の料金版
     * @param budgetUsd
     *     月間上限額（USD）
     * @param reconciled
     *     照合済みの場合はtrue
     * @return 処理件数
     */
    int changePolicy(@Param("usageMonth") LocalDate usageMonth,
            @Param("expectedVersion") String expectedVersion, @Param("priceVersion") String priceVersion,
            @Param("budgetUsd") BigDecimal budgetUsd, @Param("reconciled") boolean reconciled);

    /**
     * 照合済みで料金版と予算が一致する月に最大見積額を確保する。
     *
     * @param usageMonth
     *     利用月初日
     * @param priceVersion
     *     受付時の料金版
     * @param maxUsd
     *     最大予約額（USD）
     * @return 処理件数
     */
    int reserve(@Param("usageMonth") LocalDate usageMonth, @Param("priceVersion") String priceVersion,
            @Param("maxUsd") BigDecimal maxUsd);

    /**
     * 元の月の予約額を解放し、取消時はゼロ、精算時は実際の見積額を計上する。<br>
     * 実際の額が最大予約額を上回った場合は未照合に戻し、新規予約を止める。
     *
     * @param usageMonth
     *     利用月初日
     * @param maxUsd
     *     最大予約額（USD）
     * @param amount
     *     精算額（USD）
     * @return 処理件数
     */
    int settle(@Param("usageMonth") LocalDate usageMonth, @Param("maxUsd") BigDecimal maxUsd,
            @Param("amount") BigDecimal amount);

    /**
     * 照合が済み、日次の参照も予約も残っていない月を削除する。
     *
     * @param threshold
     *     削除対象の最終日
     * @return 処理件数
     */
    int deleteExpired(@Param("threshold") LocalDate threshold);
}
