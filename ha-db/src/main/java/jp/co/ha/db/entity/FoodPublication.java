package jp.co.ha.db.entity;

import java.time.LocalDate;

/**
 * 本表の公開先と取込処理権、巻き戻しを防ぐ最大改訂順を保持する。
 *
 * @param publicationId
 *     本表の固定ID
 * @param versionId
 *     成分表版ID
 * @param activeImportId
 *     処理権を持つ取込ID。空きなら未指定
 * @param generation
 *     公開世代
 * @param maxUpdatedOn
 *     公開済みの最大原表更新日。初回は未指定
 * @param maxCorrectionNo
 *     最大更新日の最終訂正順。初回は未指定
 * @version 1.0.0
 */
public record FoodPublication(
        int publicationId, Long versionId, Long activeImportId, long generation,
        LocalDate maxUpdatedOn, Integer maxCorrectionNo) {
}
