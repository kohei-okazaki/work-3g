package jp.co.ha.db.condition;

import java.util.Objects;

/**
 * 健康情報の詳細検索で本人の所有する行を特定する条件。
 *
 * @param seqHealthInfoId
 *     健康情報ID
 * @param seqUserId
 *     所有者のユーザID
 * @version 1.0.0
 */
public record CompositeHealthInfoKey(Long seqHealthInfoId, Long seqUserId) {

    /**
     * 所有者を照合できないキーの生成を防ぐ。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     所有者のユーザID
     */
    public CompositeHealthInfoKey {
        Objects.requireNonNull(seqHealthInfoId, "健康情報IDは必須です");
        Objects.requireNonNull(seqUserId, "ユーザIDは必須です");
    }
}
