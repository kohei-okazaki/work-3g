package jp.co.ha.db.dto;

import java.time.LocalDate;

/**
 * 食品と一緒に保存し、画面と一般 API に表示する出典。
 *
 * @param edition
 *     原表名
 * @param updatedOn
 *     原表更新日
 * @param correctionDate
 *     訂正日。未訂正なら null
 * @param correctionNo
 *     訂正順
 * @param citation
 *     出典文
 * @param sourceUrl
 *     原表へのリンク
 * @version 1.0.0
 */
public record FoodCitation(String edition, LocalDate updatedOn, LocalDate correctionDate,
        int correctionNo, String citation, String sourceUrl) {
}
