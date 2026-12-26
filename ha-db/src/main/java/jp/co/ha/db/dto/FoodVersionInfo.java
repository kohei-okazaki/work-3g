package jp.co.ha.db.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 取込元を特定できる版情報と公開時の照合条件。
 *
 * @param versionId
 *     成分表版ID
 * @param importId
 *     取込ID
 * @param edition
 *     成分表の版名
 * @param publicationMonth
 *     公表年月（YYYY-MM）
 * @param updatedOn
 *     原表更新日
 * @param correctionDate
 *     訂正日。訂正なしは未指定
 * @param correctionNo
 *     同日訂正順
 * @param citation
 *     出典文
 * @param sourceUrl
 *     出典URL
 * @param layoutId
 *     レイアウト識別子
 * @param verificationNote
 *     正誤表との照合結果。省略可
 * @param startGeneration
 *     取込開始時の公開世代
 * @param versionStatus
 *     版の公開状態
 * @param publishedAt
 *     公開日時。未公開時は未指定
 * @version 1.0.0
 */
public record FoodVersionInfo(
        Long versionId, Long importId, String edition, String publicationMonth, LocalDate updatedOn,
        LocalDate correctionDate, int correctionNo, String citation, String sourceUrl,
        String layoutId, String verificationNote, long startGeneration, String versionStatus,
        LocalDateTime publishedAt) {
}
