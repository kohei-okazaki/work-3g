package jp.co.ha.business.api.healthinfoapp.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;

/**
 * 過去の食事を現行版で再利用するための下書き。
 *
 * @param date
 *     食事日
 * @param mealType
 *     食事区分
 * @param source
 *     参照版と出典
 * @param items
 *     再利用する食品の候補
 * @version 1.0.0
 */
public record MealDraft(LocalDate date, String mealType, FoodSource source, List<Candidate> items) {

    /**
     * 再利用の候補を取得時の順序で固定する。
     *
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @param source
     *     参照版と出典
     * @param items
     *     再利用する食品の候補
     */
    public MealDraft {
        items = List.copyOf(items);
    }

    /**
     * 過去の食品と再選択できる現行版の成分値。
     *
     * @param foodNo
     *     食品番号
     * @param weightG
     *     可食部の重量（g）
     * @param previousVersionId
     *     登録時の参照版ID
     * @param previousName
     *     登録時の食品名
     * @param available
     *     現行版で選択できるか
     * @param food
     *     選択可能な場合だけ返す現行版の食品情報
     * @param nutrients
     *     選択可能な場合だけ返す換算値
     * @version 1.0.0
     */
    public record Candidate(String foodNo, BigDecimal weightG, long previousVersionId, String previousName,
            boolean available,
            @JsonInclude(JsonInclude.Include.NON_NULL) Food food,
            @JsonInclude(JsonInclude.Include.NON_NULL) List<Nutrient> nutrients) {

        /**
         * 選択可能な食品の換算値だけを保持する。
         *
         * @param foodNo
         *     食品番号
         * @param weightG
         *     可食部の重量（g）
         * @param previousVersionId
         *     登録時の参照版ID
         * @param previousName
         *     登録時の食品名
         * @param available
         *     現行版で選択できるか
         * @param food
         *     選択可能な場合だけ返す現行版の食品情報
         * @param nutrients
         *     選択可能な場合だけ返す換算値
         */
        public Candidate {
            nutrients = nutrients == null ? null : List.copyOf(nutrients);
        }
    }
}
