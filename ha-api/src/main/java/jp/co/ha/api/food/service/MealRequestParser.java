package jp.co.ha.api.food.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;

/**
 * 食事とよく利用する食品の入力項目を検証し、業務処理に渡す値へ変換する。
 *
 * @version 1.0.0
 */
@Component
public class MealRequestParser {

    /** 栄養操作の認可と入出力の共通処理 */
    private final FoodApiSupport foodApiSupport;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param foodApiSupport
     *     栄養操作の認可と入出力の共通処理
     */
    public MealRequestParser(FoodApiSupport foodApiSupport) {
        this.foodApiSupport = foodApiSupport;
    }

    /**
     * 入力可能な食品番号、内容の照合値、重量と既存の明細IDだけを共通業務へ渡す。
     *
     * @param fields
     *     食事の項目
     * @param editing
     *     更新であればtrue
     * @return 食事入力
     * @throws FoodSelectionException
     *     明細が配列でない場合
     */
    Input input(Map<?, ?> fields, boolean editing) {
        if (!(fields.get("items") instanceof List<?> items)) {
            throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
        return new Input(foodApiSupport.date(fields.get("date")), text(fields.get("meal_type")),
                fields.containsKey("memo") ? text(fields.get("memo")) : null,
                items.stream().map(item -> selection(item, editing)).toList());
    }

    /**
     * 未定義項目とオブジェクト以外を拒否する。
     *
     * @param value
     *     入力
     * @param allowed
     *     許可する項目名
     * @return 検査済みの項目
     * @throws FoodSelectionException
     *     項目が許可されない場合
     */
    Map<?, ?> fields(Object value, String... allowed) {
        if (value instanceof Map<?, ?> fields && Set.of(allowed).containsAll(fields.keySet())) {
            return fields;
        }
        throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
    }

    /**
     * 64ビットを超える値や小数の識別子を拒否する。
     *
     * @param value
     *     入力値
     * @return 整数値
     */
    long id(Object value) {
        require(value instanceof Integer || value instanceof Long);
        return ((Number) value).longValue();
    }

    /**
     * 文字列以外を拒否する。
     *
     * @param value
     *     入力値
     * @return 入力文字列
     */
    String text(Object value) {
        require(value instanceof String);
        return (String) value;
    }

    /**
     * 省略時は先頭ページとする。
     *
     * @param query
     *     クエリ項目
     * @return ページ番号
     */
    int page(MultiValueMap<String, String> query) {
        return query.containsKey("page") ? Integer.parseInt(foodApiSupport.digits(query, "page")) : 0;
    }

    /**
     * 形式違反の情報を応答やログに含めない。
     *
     * @param valid
     *     検証結果
     * @throws FoodSelectionException
     *     要求形式に違反した場合
     */
    void require(boolean valid) {
        if (!valid) {
            throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
    }

    /**
     * 文字列や浮動小数点への暗黙変換を避けて明細を読む。
     *
     * @param item
     *     明細のJSON
     * @param editing
     *     更新であればtrue
     * @return 明細の入力
     */
    private Selection selection(Object item, boolean editing) {
        var row = fields(item, "detail_id", "food_no", "selection_hash", "weight_g");
        Long detailId = null;
        if (row.containsKey("detail_id")) {
            require(editing && !row.containsKey("selection_hash"));
            detailId = id(row.get("detail_id"));
        }
        var weight = row.get("weight_g");
        require(weight instanceof Number);
        String selectionHash = detailId == null ? text(row.get("selection_hash")) : null;
        require(detailId != null || selectionHash.matches("[0-9a-f]{64}"));
        return new Selection(detailId, text(row.get("food_no")), selectionHash,
                new BigDecimal(weight.toString()));
    }
}
