package jp.co.ha.db.condition;

/**
 * 有効な健康情報の件数取得で指定できる条件。両方を省略すると管理画面用の総件数を取得する。<br>
 * 所有者の指定が必須の詳細検索には使用しない。
 *
 * @param seqHealthInfoId
 *     健康情報ID。未指定時は健康情報IDで絞り込まない
 * @param seqUserId
 *     ユーザID。未指定時はユーザIDで絞り込まない
 * @version 1.0.0
 */
public record HealthInfoCountCondition(Long seqHealthInfoId, Long seqUserId) {
}
