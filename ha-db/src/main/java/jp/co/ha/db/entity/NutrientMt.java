package jp.co.ha.db.entity;

/**
 * 版ごとの成分識別子と単位・表示条件を保持する。
 *
 * @param versionId
 *     成分表版ID
 * @param nutrientCode
 *     成分コード
 * @param nutrientName
 *     成分名
 * @param unit
 *     原表の単位
 * @param displayScale
 *     表示小数桁
 * @param displayOrder
 *     表示順
 * @version 1.0.0
 */
public record NutrientMt(
        Long versionId, String nutrientCode, String nutrientName, String unit, int displayScale,
        int displayOrder) {
}
