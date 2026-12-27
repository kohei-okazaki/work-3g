package jp.co.ha.batch.nutrition;

import java.time.LocalDate;

import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.db.entity.FoodVersion;

/**
 * 原本の内容に対応する承認済みの書誌情報と検算基準。
 *
 * @param fileName
 *     S3 で受け付ける本表名
 * @param sha256
 *     未編集の原本のチェックサム
 * @param updatedOn
 *     原表更新日
 * @param correctionDate
 *     正誤表の日付。訂正がなければ未指定
 * @param correctionNo
 *     同日訂正順
 * @param check
 *     承認済みの群・成分・状態の分布
 * @param sourceUrl
 *     利用者向け出典リンク
 * @param verificationNote
 *     正誤表と照合した結果
 * @version 1.0.0
 */
public record FoodTableRevision(String fileName, String sha256, LocalDate updatedOn,
        LocalDate correctionDate, int correctionNo, FoodImportCheck check, String sourceUrl,
        String verificationNote) {

    /**
     * 八訂増補2023年の本表に対応する版を作る。
     *
     * @param importId
     *     原本を取得した取込ID
     * @return 未採番の版情報
     */
    FoodVersion version(long importId) {
        String edition = "日本食品標準成分表（八訂）増補2023年";
        return new FoodVersion(importId, edition, "2023-04", updatedOn, correctionDate, correctionNo,
                "出典：文部科学省「" + edition + "」", sourceUrl, "MEXT-2023-CH2", verificationNote);
    }
}
