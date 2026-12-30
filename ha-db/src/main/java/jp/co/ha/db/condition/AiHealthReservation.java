package jp.co.ha.db.condition;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 利用枠を確保するときの単価・利用日と予約期限を保持する。
 *
 * @param usageDate
 *     利用日
 * @param priceVersion
 *     受付時の料金版
 * @param inputRate
 *     入力百万トークン単価
 * @param outputRate
 *     出力百万トークン単価
 * @param maxUsd
 *     最大予約額（USD）
 * @param reservedAt
 *     予約日時
 * @param reservedUntil
 *     送信許可期限
 * @param baseDate
 *     定期基準日。手動はnull
 * @version 1.0.0
 */
public record AiHealthReservation(LocalDate usageDate, String priceVersion, BigDecimal inputRate,
        BigDecimal outputRate, BigDecimal maxUsd, LocalDateTime reservedAt, LocalDateTime reservedUntil,
        LocalDate baseDate) {

    @Override
    public String toString() {
        return "AiHealthReservation";
    }
}
