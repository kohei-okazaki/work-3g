package jp.co.ha.db.dto;

import java.util.stream.IntStream;

/**
 * 食品行を単位とした取込結果。除外行は読込食品数に含めない。
 *
 * @param readCount
 *     読込食品数
 * @param insertCount
 *     追加食品数
 * @param updateCount
 *     変更食品数
 * @param skipCount
 *     同一食品数
 * @param errorCount
 *     エラー食品数
 * @param removedCount
 *     廃止食品数
 * @param excludedCount
 *     除外行数
 * @version 1.0.0
 */
public record FoodImportCounts(
        int readCount, int insertCount, int updateCount, int skipCount, int errorCount,
        int removedCount, int excludedCount) {

    /**
     * 失敗記録にも保存できる非負の件数だけを受け付ける。
     *
     * @param readCount
     *     読込食品数
     * @param insertCount
     *     追加食品数
     * @param updateCount
     *     変更食品数
     * @param skipCount
     *     同一食品数
     * @param errorCount
     *     エラー食品数
     * @param removedCount
     *     廃止食品数
     * @param excludedCount
     *     除外行数
     * @throws IllegalArgumentException
     *     負の件数を含む場合
     */
    public FoodImportCounts {
        if (IntStream.of(readCount, insertCount, updateCount, skipCount, errorCount, removedCount, excludedCount)
                .anyMatch(count -> count < 0)) {
            throw new IllegalArgumentException("取込件数に負の値は指定できません");
        }
    }
}
