package jp.co.ha.business.workout.dto;

/**
 * 独自種目の定義。所有者は認証結果から決定する。
 *
 * @param category
 *     運動分類コード
 * @param name
 *     器具を含む種目名
 * @param bodyPart
 *     筋トレの対象部位。他は未指定
 * @param recordType
 *     記録方法
 * @version 1.0.0
 */
public record ExerciseInputDefinition(String category, String name, String bodyPart,
        String recordType) {
}
