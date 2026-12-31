package jp.co.ha.db.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 予約・送信許可時に本体から読み直した実行条件。集計・回答本文を含めない。
 *
 * @param periodType
 *     週月区分
 * @param endDate
 *     対象期間の末日
 * @param consentGeneration
 *     同意世代
 * @param scheduleGeneration
 *     定期設定の世代。手動はnull
 * @param modelId
 *     モデルまたは推論プロファイル
 * @param routeId
 *     呼び出し元リージョン
 * @param stub
 *     スタブ利用時はtrue
 * @param expiresAt
 *     実行期限
 * @version 1.0.0
 */
public record AiHealthExecution(String periodType, LocalDate endDate, long consentGeneration,
        Long scheduleGeneration, String modelId, String routeId, boolean stub, LocalDateTime expiresAt) {

    @Override
    public String toString() {
        return "AiHealthExecution";
    }
}
