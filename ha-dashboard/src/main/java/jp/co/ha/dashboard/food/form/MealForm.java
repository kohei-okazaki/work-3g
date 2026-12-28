package jp.co.ha.dashboard.food.form;

import java.io.Serializable;
import java.util.List;

/**
 * 本人のセッションでのみ保持する食事入力。
 *
 * @param mealId
 *     編集時の食事ID。新規時はnull
 * @param revision
 *     編集開始時の世代。新規時はnull
 * @param date
 *     食事日
 * @param mealType
 *     食事区分
 * @param memo
 *     メモ。未入力時はnull
 * @param rows
 *     入力順の食品
 * @param back
 *     栄養管理または履歴の復帰先
 * @param favoritePage
 *     よく利用する食品のページ
 * @version 1.0.0
 */
public record MealForm(Long mealId, Long revision, String date, String mealType, String memo,
        List<Row> rows, String back, int favoritePage) implements Serializable {

    /**
     * 別の画面操作で同じ明細が書き換わることを防ぐ。
     *
     * @param mealId
     *     編集時の食事ID。新規時はnull
     * @param revision
     *     編集開始時の世代。新規時はnull
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @param memo
     *     メモ。未入力時はnull
     * @param rows
     *     入力順の食品
     * @param back
     *     栄養管理または履歴の復帰先
     * @param favoritePage
     *     よく利用する食品のページ
     */
    public MealForm {
        rows = List.copyOf(rows);
    }

    /**
     * 重量の入力途中も食品と選択内容の確認値を保持する。
     *
     * @param detailId
     *     保存済みの明細ID。追加分はnull
     * @param foodNo
     *     食品番号
     * @param selectionHash
     *     追加時の食品内容の照合値。既存明細なら null
     * @param foodName
     *     食品名
     * @param cookingState
     *     調理状態。記載がなければnull
     * @param weight
     *     重量の入力文字列
     * @param previous
     *     再利用元や切替前の食品の説明。通常はnull
     * @param available
     *     現在のマスタで選択できるか
     * @version 1.0.0
     */
    public record Row(Long detailId, String foodNo, String selectionHash, String foodName, String cookingState,
            String weight, String previous, boolean available) implements Serializable {

        /**
         * 選択内容は固定し入力中の重量だけを置き換える。
         *
         * @param grams
         *     重量の入力
         * @return 変更後の明細
         */
        public Row withWeight(String grams) {
            return new Row(detailId, foodNo, selectionHash, foodName, cookingState, grams, previous, available);
        }
    }
}
