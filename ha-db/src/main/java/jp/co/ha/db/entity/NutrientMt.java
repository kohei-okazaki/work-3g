package jp.co.ha.db.entity;

/**
 * 成分識別子と単位・表示条件を保持する。
 *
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
        String nutrientCode, String nutrientName, String unit, int displayScale,
        int displayOrder) {
}
