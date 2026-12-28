package jp.co.ha.db.dto;

/**
 * 標準または本人の種目と分類の組。
 *
 * @param exerciseId
 *     運動種目ID
 * @param category
 *     運動分類コード
 * @param categoryName
 *     運動分類名
 * @param name
 *     器具を含む種目名
 * @param bodyPart
 *     筋トレの対象部位。他は未指定
 * @param recordType
 *     記録方法
 * @version 1.0.0
 */
public record ExerciseDefinition(Long exerciseId, String category, String categoryName,
        String name, String bodyPart, String recordType) {
}
