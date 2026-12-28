package jp.co.ha.db.dto;

import java.util.stream.IntStream;

/**
 * 食品行を単位とした取込結果。除外行は読込食品数に含めない。
 *
 * @param readCount
 *     読込食品数
 * @param insertCount
 *     追加食品数
 * @param errorCount
 *     エラー食品数
 * @param excludedCount
 *     除外行数
 * @version 1.0.0
 */
public record FoodImportCounts(
        int readCount, int insertCount, int errorCount,
        int excludedCount) {

    /**
     * 失敗記録にも保存できる非負の件数だけを受け付ける。
     *
     * @param readCount
     *     読込食品数
     * @param insertCount
     *     追加食品数
     * @param errorCount
     *     エラー食品数
     * @param excludedCount
     *     除外行数
     * @throws IllegalArgumentException
     *     負の件数を含む場合
     */
    public FoodImportCounts {
        if (IntStream.of(readCount, insertCount, errorCount, excludedCount)
                .anyMatch(count -> count < 0)) {
            throw new IllegalArgumentException("取込件数に負の値は指定できません");
        }
    }
}
