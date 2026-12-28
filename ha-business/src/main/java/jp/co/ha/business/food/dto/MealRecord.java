package jp.co.ha.business.food.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;
import jp.co.ha.db.dto.FoodCitation;

/**
 * 本人の食事に保存した明細、合計と出典をまとめる。
 *
 * @param mealId
 *     新規確認時はnull
 * @param revision
 *     更新世代
 * @param date
 *     食事日
 * @param mealType
 *     食事区分
 * @param memo
 *     メモ。未入力時はnull
 * @param items
 *     入力順の明細
 * @param totals
 *     未丸めの成分別合計
 * @param sources
 *     出典の一覧
 * @version 1.0.0
 */
public record MealRecord(Long mealId, long revision, LocalDate date, String mealType, String memo,
        List<Item> items, List<Total> totals, List<FoodCitation> sources) {

    /**
     * 明細、合計、出典を取得時の順に固定する。
     *
     * @param mealId
     *     新規確認時はnull
     * @param revision
     *     更新世代
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @param memo
     *     メモ。未入力時はnull
     * @param items
     *     入力順の明細
     * @param totals
     *     未丸めの成分別合計
     * @param sources
     *     出典の一覧
     */
    public MealRecord {
        items = List.copyOf(items);
        totals = List.copyOf(totals);
        sources = List.copyOf(sources);
    }

    /**
     * 入力可能な項目だけを受け取る。
     *
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @param memo
     *     メモ。未入力時はnull
     * @param items
     *     入力順の明細
     * @version 1.0.0
     */
    public record Input(LocalDate date, String mealType, String memo, List<Selection> items) implements Serializable {

        /**
         * 検証中の明細の差し替えを防ぐ。
         *
         * @param date
         *     食事日
         * @param mealType
         *     食事区分
         * @param memo
         *     メモ。未入力時はnull
         * @param items
         *     入力順の明細
         */
        public Input {
            items = List.copyOf(items);
        }
    }

    /**
     * 選択した食品と重量。
     *
     * @param detailId
     *     既存の明細ID。追加時はnull
     * @param foodNo
     *     食品番号
     * @param selectionHash
     *     新規選択時の照合値。既存明細では null
     * @param weightG
     *     可食部の重量（g）
     * @version 1.0.0
     */
    public record Selection(Long detailId, String foodNo, String selectionHash, BigDecimal weightG) implements Serializable {
    }

    /**
     * 確定後の識別子。
     *
     * @param mealId
     *     食事ID
     * @param revision
     *     更新世代
     * @version 1.0.0
     */
    public record Saved(long mealId, long revision) {
    }

    /**
     * 明細に適用した食品と成分。
     *
     * @param detailId
     *     明細ID。新規確認時はnull
     * @param food
     *     食品の表示情報
     * @param weightG
     *     可食部の重量（g）
     * @param nutrients
     *     換算後の成分
     * @param source
     *     登録時の出典
     * @version 1.0.0
     */
    public record Item(Long detailId, Food food, BigDecimal weightG, List<Nutrient> nutrients,
            @JsonIgnore FoodCitation source) {

        /**
         * 成分の並びを固定する。
         *
         * @param detailId
         *     明細ID。新規確認時はnull
         * @param food
         *     食品の表示情報
         * @param weightG
         *     可食部の重量（g）
         * @param nutrients
         *     換算後の成分
         * @param source
         *     登録時の出典
         */
        public Item {
            nutrients = List.copyOf(nutrients);
        }

        /**
         * 既存の食品を維持した入力を返す。
         *
         * @return 明細入力
         */
        public Selection selection() {
            return new Selection(detailId, food.foodNo(), food.selectionHash(), weightG);
        }
    }

    /**
     * 成分の判明分と欠損の内訳。
     *
     * @param code
     *     成分コード
     * @param name
     *     成分名
     * @param unit
     *     単位
     * @param scale
     *     表示小数桁
     * @param total
     *     数値を持つ明細の和。全て不明ならnull
     * @param status
     *     完全、一部、不明の区分
     * @param knownCount
     *     数値のある明細数
     * @param itemCount
     *     全明細数
     * @param flags
     *     推定や欠損の種類
     * @version 1.0.0
     */
    public record Total(String code, String name, String unit, int scale, BigDecimal total, String status,
            int knownCount, int itemCount, List<String> flags) {

        /**
         * 集計時の状態を保持する。
         *
         * @param code
         *     成分コード
         * @param name
         *     成分名
         * @param unit
         *     単位
         * @param scale
         *     表示小数桁
         * @param total
         *     数値を持つ明細の和。全て不明ならnull
         * @param status
         *     完全、一部、不明の区分
         * @param knownCount
         *     数値のある明細数
         * @param itemCount
         *     全明細数
         * @param flags
         *     推定や欠損の種類
         */
        public Total {
            flags = List.copyOf(flags);
        }

        /**
         * 合計を食品と同じ桁で表示し、数値のない理由や推定を添える。
         *
         * @return 単位と注記付きの表示
         */
        public String display() {
            String reasons = flags.stream()
                    .map(flag -> flag.equals("ESTIMATED") || flag.equals("ESTIMATED_ZERO") ? "推定含む"
                            : new Nutrient(code, name, unit, scale, null, flag, null, false, null, null, 0).display())
                    .distinct().collect(Collectors.joining("・"));
            if (total == null) {
                return reasons;
            }
            String amount = new Nutrient(code, name, unit, scale, total, "VALUE", null, false, null, null, 0).display();
            return amount + ("PARTIAL".equals(status) ? "（一部のみ）" : "")
                    + (reasons.isEmpty() ? "" : " " + reasons);
        }
    }

    /**
     * 食事単位の履歴ページ。
     *
     * @param items
     *     日付、区分、食事ID順の食事
     * @param page
     *     0始まりのページ番号
     * @param hasNext
     *     次のページがあるか
     * @version 1.0.0
     */
    public record History(List<MealRecord> items, int page, boolean hasNext) {

        /**
         * ページ内の順序を固定する。
         *
         * @param items
         *     日付、区分、食事ID順の食事
         * @param page
         *     0始まりのページ番号
         * @param hasNext
         *     次のページがあるか
         */
        public History {
            items = List.copyOf(items);
        }
    }

    /**
     * マスタでの再利用候補。元のメモと明細IDを含めない。
     *
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @param source
     *     マスタの出典
     * @param items
     *     入力順の明細
     * @version 1.0.0
     */
    public record Draft(LocalDate date, String mealType, FoodCitation source, List<Candidate> items) {

        /**
         * 候補を固定する。
         *
         * @param date
         *     食事日
         * @param mealType
         *     食事区分
         * @param source
         *     マスタの出典
         * @param items
         *     入力順の明細
         */
        public Draft {
            items = List.copyOf(items);
        }
    }

    /**
     * 廃止時にも元の食品を区別できる候補。
     *
     * @param foodNo
     *     食品番号
     * @param weightG
     *     可食部の重量（g）
     * @param previousName
     *     元の食品名
     * @param previousEnergy
     *     保存時のエネルギー。成分定義がない場合はnull
     * @param available
     *     現在のマスタで選択できるか
     * @param food
     *     現行の食品。廃止はnull
     * @param nutrients
     *     現行の換算値。廃止は空
     * @version 1.0.0
     */
    public record Candidate(String foodNo, BigDecimal weightG, String previousName,
            Nutrient previousEnergy, boolean available, Food food, List<Nutrient> nutrients) {

        /**
         * 現行マスタの換算結果を固定する。
         *
         * @param foodNo
         *     食品番号
         * @param weightG
         *     可食部の重量（g）
         * @param previousName
         *     元の食品名
         * @param previousEnergy
         *     保存時のエネルギー。成分定義がない場合はnull
         * @param available
         *     現在のマスタで選択できるか
         * @param food
         *     現行の食品。廃止はnull
         * @param nutrients
         *     現行の換算値。廃止は空
         */
        public Candidate {
            nutrients = List.copyOf(nutrients);
        }
    }

    /**
     * よく利用する食品の本人分のページ。
     *
     * @param source
     *     マスタの出典
     * @param items
     *     登録日時の新しい順の食品
     * @param page
     *     0始まりのページ番号
     * @param hasNext
     *     次のページがあるか
     * @version 1.0.0
     */
    public record Favorites(FoodCitation source, List<Favorite> items, int page, boolean hasNext) {

        /**
         * ページ内の順序を固定する。
         *
         * @param source
         *     マスタの出典
         * @param items
         *     登録日時の新しい順の食品
         * @param page
         *     0始まりのページ番号
         * @param hasNext
         *     次のページがあるか
         */
        public Favorites {
            items = List.copyOf(items);
        }
    }

    /**
     * よく利用する食品。
     *
     * @param foodNo
     *     食品番号
     * @param registeredName
     *     登録時の食品名
     * @param available
     *     現在のマスタで選択できるか
     * @param food
     *     マスタでの食品。廃止時はnull
     * @version 1.0.0
     */
    public record Favorite(String foodNo, String registeredName, boolean available, Food food) {
    }
}
