package jp.co.ha.business.api.healthinfoapp.response;

import java.util.List;

/**
 * 公開版の栄養素定義一覧。
 *
 * @param source
 *     参照版と出典
 * @param nutrients
 *     表示順の栄養素定義
 * @version 1.0.0
 */
public record NutrientList(FoodSource source, List<Definition> nutrients) {

    /**
     * 公開版の栄養素と表示順を固定する。
     *
     * @param source
     *     参照版と出典
     * @param nutrients
     *     表示順の栄養素定義
     */
    public NutrientList {
        nutrients = List.copyOf(nutrients);
    }

    /**
     * 栄養素の表示に使用する情報。
     *
     * @param code
     *     栄養素コード
     * @param name
     *     栄養素名
     * @param unit
     *     表示単位
     * @param scale
     *     小数点以下の表示桁数
     * @param displayOrder
     *     表示順
     * @version 1.0.0
     */
    public record Definition(String code, String name, String unit, int scale, int displayOrder) {
    }
}
