package jp.co.ha.dashboard.view;

import java.math.BigDecimal;

import org.springframework.validation.BindingResult;

import jp.co.ha.business.dto.BodyComposition;

/**
 * 体組成の相関チェック結果を実測・目標の入力欄に対応付ける。
 *
 * @version 1.0.0
 */
public final class BodyCompositionErrors {

    /**
     * インスタンス化を禁止する。
     */
    private BodyCompositionErrors() {
    }

    /**
     * フォーム全体の検証に失敗した場合だけ、同じ業務判定で違反項目を特定する。
     *
     * @param result
     *     フォームの検証結果
     * @param values
     *     体組成の入力値
     * @param weight
     *     対応する体重
     * @param goal
     *     目標の入力欄ならtrue
     */
    public static void associate(BindingResult result, BodyComposition values, BigDecimal weight, boolean goal) {
        if (!result.hasFieldErrors("compositionValid")) {
            return;
        }
        if (!new BodyComposition(values.bodyFatPercentage(), null, null).validFor(weight)) {
            result.rejectValue(goal ? "goalBodyFatPercentage" : "bodyFatPercentage", "invalid",
                    "体脂肪率は0超100未満の値を小数第3位までで入力してください。");
        }
        if (!new BodyComposition(null, values.muscleMass(), null).validFor(weight)) {
            result.rejectValue(goal ? "goalMuscleMass" : "muscleMass", "invalid",
                    goal ? "目標筋肉量は目標体重以下の正数を小数第3位までで入力してください。"
                            : "筋肉量は体重以下の正数を小数第3位までで入力してください。");
        }
        if (!new BodyComposition(null, null, values.waistCircumference()).validFor(weight)) {
            result.rejectValue(goal ? "goalWaistCircumference" : "waistCircumference", "invalid",
                    "腹囲は0超1000未満の値を小数第3位までで入力してください。");
        }
    }
}
