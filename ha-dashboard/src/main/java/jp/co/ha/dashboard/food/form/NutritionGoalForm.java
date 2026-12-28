package jp.co.ha.dashboard.food.form;

import java.io.Serializable;
import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import jp.co.ha.business.food.dto.NutritionTargets.Goals;

/**
 * 入力誤りでも元の文字列を再表示し、明示された空欄だけを未設定として扱う。
 *
 * @param energyKcal
 *     摂取カロリー
 * @param proteinG
 *     たんぱく質
 * @param fatG
 *     脂質
 * @param carbohydrateG
 *     炭水化物
 * @version 1.0.0
 */
public record NutritionGoalForm(
        @NotNull(message = ENERGY_ERROR) @Pattern(regexp = "(?:[1-9][0-9]{0,4})?", message = ENERGY_ERROR) String energyKcal,
        @NotNull(message = GRAMS_ERROR) @Pattern(regexp = GRAMS, message = GRAMS_ERROR) String proteinG,
        @NotNull(message = GRAMS_ERROR) @Pattern(regexp = GRAMS, message = GRAMS_ERROR) String fatG,
        @NotNull(message = GRAMS_ERROR) @Pattern(regexp = GRAMS, message = GRAMS_ERROR) String carbohydrateG)
        implements Serializable {

    /** g 単位は小数第1位まで。ゼロ・指数表記・符号を受け付けない。 */
    private static final String GRAMS = "(?:[1-9][0-9]{0,3}(?:[.][0-9])?|0[.][1-9])?";
    /** エネルギーの修正方法 */
    private static final String ENERGY_ERROR = "1〜99,999 kcal の範囲で半角の整数を入力するか、空欄にしてください。";
    /** 三大栄養素の修正方法 */
    private static final String GRAMS_ERROR = "0.1〜9,999.9 g の範囲で半角数字を小数第1位まで入力するか、空欄にしてください。";

    /**
     * 適用中の設定から初期表示を作る。
     *
     * @param goals
     *     1日当たりの目標
     * @return 未設定を空欄にした入力欄
     */
    public static NutritionGoalForm from(Goals goals) {
        return new NutritionGoalForm(text(goals.energyKcal()), text(goals.proteinG()),
                text(goals.fatG()), text(goals.carbohydrateG()));
    }

    /**
     * 形式検証を通過した4項目を一括更新用に変換する。
     *
     * @return 当日から適用する目標
     */
    public Goals goals() {
        return new Goals(amount(energyKcal), amount(proteinG), amount(fatG), amount(carbohydrateG));
    }

    @Override
    public String toString() {
        return "NutritionGoalForm";
    }

    /**
     * DB の小数を指数表記にせず入力欄に戻す。
     *
     * @param amount
     *     設定値
     * @return 入力値または空欄
     */
    private static String text(BigDecimal amount) {
        return amount == null ? "" : amount.toPlainString();
    }

    /**
     * 目標値は丸めずに業務処理へ渡す。
     *
     * @param input
     *     検証済みの文字列
     * @return 設定する量。空欄ならnull
     */
    private static BigDecimal amount(String input) {
        return input.isEmpty() ? null : new BigDecimal(input);
    }
}
