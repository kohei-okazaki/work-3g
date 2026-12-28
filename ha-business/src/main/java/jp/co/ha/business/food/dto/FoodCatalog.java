package jp.co.ha.business.food.dto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.NutrientMt;

/**
 * 新規選択用のマスタと食品群。
 *
 * @param source
 *     出典
 * @param categories
 *     分類コード順の食品群
 * @version 1.0.0
 */
public record FoodCatalog(FoodCitation source, List<FoodCategoryMt> categories) {

    /**
     * 食品群を固定する。
     *
     * @param source
     *     出典
     * @param categories
     *     分類コード順の食品群
     */
    public FoodCatalog {
        categories = List.copyOf(categories);
    }

    /**
     * 同じマスタの分類と検索結果。
     *
     * @param catalog
     *     出典と分類
     * @param items
     *     表示対象の食品
     * @param page
     *     0始まりのページ番号
     * @param hasNext
     *     次のページが存在する場合はtrue
     * @version 1.0.0
     */
    public record Page(FoodCatalog catalog, List<Item> items, int page, boolean hasNext) {

        /**
         * 取得したページの食品順と内容を固定する。
         *
         * @param catalog
         *     出典と分類
         * @param items
         *     表示対象の食品
         * @param page
         *     0始まりのページ番号
         * @param hasNext
         *     次のページが存在する場合はtrue
         */
        public Page {
            items = List.copyOf(items);
        }
    }

    /**
     * 食品と検索結果に表示する主成分。
     *
     * @param food
     *     選択可能な食品
     * @param nutrients
     *     基準重量当たりの主成分
     * @version 1.0.0
     */
    public record Item(Food food, List<Nutrient> nutrients) {

        /**
         * 食品ごとの主成分を固定する。
         *
         * @param food
         *     選択可能な食品
         * @param nutrients
         *     基準重量当たりの主成分
         */
        public Item {
            nutrients = List.copyOf(nutrients);
        }
    }

    /**
     * 調理状態を含む選択単位。
     *
     * @param foodNo
     *     先頭ゼロを保持する食品番号
     * @param foodName
     *     原表の食品名
     * @param categoryCode
     *     食品群コード
     * @param categoryName
     *     食品群名
     * @param cookingState
     *     調理状態。不明ならnull
     * @param baseWeightG
     *     可食部の基準重量
     * @param selectionHash
     *     新規選択の照合値。保存済み明細と検索一覧では null
     * @version 1.0.0
     */
    public record Food(String foodNo, String foodName, String categoryCode, String categoryName,
            String cookingState, BigDecimal baseWeightG,
            @JsonInclude(JsonInclude.Include.NON_NULL) String selectionHash) {
    }

    /**
     * 選択した食品の基準値と摂取量に応じた成分。
     *
     * @param source
     *     出典
     * @param food
     *     選択した食品
     * @param refuseRate
     *     廃棄率
     * @param remarks
     *     原表の備考。なければnull
     * @param weightG
     *     可食部の重量
     * @param baseNutrients
     *     基準値
     * @param nutrients
     *     換算値
     * @version 1.0.0
     */
    public record Serving(FoodCitation source, Food food, int refuseRate, String remarks,
            BigDecimal weightG, List<Nutrient> baseNutrients, List<Nutrient> nutrients) {

        /**
         * 基準値と換算値の対応がずれないよう両方の表示順を固定する。
         *
         * @param source
         *     出典
         * @param food
         *     選択した食品
         * @param refuseRate
         *     廃棄率
         * @param remarks
         *     原表の備考。なければnull
         * @param weightG
         *     可食部の重量
         * @param baseNutrients
         *     基準値
         * @param nutrients
         *     換算値
         */
        public Serving {
            baseNutrients = List.copyOf(baseNutrients);
            nutrients = List.copyOf(nutrients);
        }
    }

    /**
     * マスタの成分定義。
     *
     * @param source
     *     出典
     * @param nutrients
     *     原表の表示順の成分定義
     * @version 1.0.0
     */
    public record Definitions(FoodCitation source, List<NutrientMt> nutrients) {

        /**
         * 成分の定義順を固定する。
         *
         * @param source
         *     出典
         * @param nutrients
         *     原表の表示順の成分定義
         */
        public Definitions {
            nutrients = List.copyOf(nutrients);
        }
    }

    /**
     * 原表の記号を維持した未丸めの成分値。
     *
     * @param code
     *     成分コード
     * @param name
     *     成分名
     * @param unit
     *     単位
     * @param scale
     *     表示小数桁
     * @param value
     *     未丸め値。微量や欠損はnull
     * @param status
     *     数値状態
     * @param noteMark
     *     付記。なければnull
     * @param energyUsed
     *     エネルギー計算の採用印
     * @param baseAmount
     *     登録時の基準値
     * @param rawValue
     *     原表記
     * @param displayOrder
     *     登録時の表示順
     * @version 1.0.0
     */
    public record Nutrient(String code, String name, String unit, int scale, BigDecimal value,
            String status, String noteMark, boolean energyUsed,
            @JsonIgnore BigDecimal baseAmount, @JsonIgnore String rawValue, @JsonIgnore int displayOrder) {

        /**
         * 基準値から指定重量で換算し、特殊値と表示情報はそのまま引き継ぐ。
         *
         * @param weight
         *     可食部重量
         * @param base
         *     保存済みの基準重量
         * @return 換算した成分
         */
        public Nutrient atWeight(BigDecimal weight, BigDecimal base) {
            BigDecimal amount = baseAmount;
            if (amount != null && weight.compareTo(base) != 0) {
                amount = amount.multiply(weight).divide(base, MathContext.DECIMAL128);
            }
            return new Nutrient(code, name, unit, scale, amount, status, noteMark, energyUsed,
                    baseAmount, rawValue, displayOrder);
        }

        /**
         * 原表の成分別精度で四捨五入する。
         *
         * @return 表示値。微量や欠損はnull
         */
        public BigDecimal rounded() {
            return value == null ? null : value.setScale(scale, RoundingMode.HALF_UP);
        }

        /**
         * 正の量を真のゼロから区別する。
         *
         * @return 丸めによってゼロになる場合の表示下限。それ以外はnull
         */
        public BigDecimal below() {
            return value != null && value.signum() > 0 && rounded().signum() == 0
                    ? BigDecimal.ONE.movePointLeft(scale) : null;
        }

        /**
         * 微量・欠損と丸め後の数値を区別し、単位を添える。
         *
         * @return 成分の表示値
         */
        public String display() {
            return switch (status) {
                case "TRACE" -> "微量";
                case "ESTIMATED_TRACE" -> "推定微量";
                case "UNMEASURED" -> "未測定";
                case "NO_STANDARD" -> "標準値なし";
                case "MISSING" -> "空欄";
                default -> {
                    var limit = below();
                    String text = limit == null ? rounded().toPlainString() + " " + unit
                            : limit.toPlainString() + " " + unit + " 未満";
                    yield status.startsWith("ESTIMATED") ? "推定 " + text : text;
                }
            };
        }
    }
}
