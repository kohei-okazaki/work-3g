package jp.co.ha.business.food.calculator;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;
import jp.co.ha.business.food.dto.MealRecord.Item;
import jp.co.ha.business.food.dto.MealRecord.Total;

/**
 * 明細ごとの未丸め値を成分コード・単位別に合計する。
 *
 * @version 1.0.0
 */
public final class MealCalculator {

    /** インスタンス化を防ぐ。 */
    private MealCalculator() {
    }

    /**
     * 合計できる成分の識別子。
     *
     * @param code
     *     成分コード
     * @param unit
     *     単位
     * @version 1.0.0
     */
    private record Key(String code, String unit) {
    }

    /**
     * 先に登場した版の表示順を保ち、版にない成分は欠損とする。
     *
     * @param items
     *     入力順の明細
     * @return 成分別の合計
     */
    public static List<Total> totals(List<Item> items) {
        var groups = items.stream().flatMap(item -> item.nutrients().stream())
                .collect(Collectors.groupingBy(n -> new Key(n.code(), n.unit()),
                        LinkedHashMap::new, Collectors.toList()));
        return groups.values().stream().map(values -> sum(values, items.size())).toList();
    }

    /**
     * 既知分だけを足し、推定ゼロと数値のない成分を区別する。
     *
     * @param values
     *     同じコード・単位の値
     * @param count
     *     食事全体の明細数
     * @return 未丸めの合計と内訳
     */
    private static Total sum(List<Nutrient> values, int count) {
        var flags = new LinkedHashSet<String>();
        var total = BigDecimal.ZERO;
        int known = 0;
        for (var value : values) {
            if (value.value() != null) {
                total = total.add(value.value());
                known++;
            }
            if (!"VALUE".equals(value.status()) && !"ZERO".equals(value.status())) {
                flags.add(value.status());
            }
        }
        if (values.size() < count) {
            flags.add("MISSING");
        }
        var first = values.getFirst();
        String status = known == count ? "COMPLETE" : known == 0 ? "UNKNOWN" : "PARTIAL";
        return new Total(first.code(), first.name(), first.unit(), first.scale(), known == 0 ? null : total,
                status, known, count, List.copyOf(flags));
    }
}
