package jp.co.ha.business.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 任意の体組成測定値と、同じ記録の体重から求める指標。
 *
 * @param bodyFatPercentage
 *     体脂肪率（%）、未登録はnull
 * @param muscleMass
 *     筋肉量（kg）、未登録はnull
 * @param waistCircumference
 *     腹囲（cm）、未登録はnull
 * @version 1.0.0
 */
public record BodyComposition(@Mask BigDecimal bodyFatPercentage, @Mask BigDecimal muscleMass,
        @Mask BigDecimal waistCircumference) {

    /**
     * 指定された項目だけ精度と範囲を検証する。
     *
     * @param weight
     *     対応する体重または目標体重
     * @return 全項目を保存可能ならtrue
     */
    public boolean validFor(BigDecimal weight) {
        return valid(bodyFatPercentage) && valid(muscleMass) && valid(waistCircumference)
                && (bodyFatPercentage == null || bodyFatPercentage.compareTo(BigDecimal.valueOf(100)) < 0)
                && (muscleMass == null || weight != null && muscleMass.compareTo(weight) <= 0);
    }

    /**
     * 永続化する3項目を転記する。
     *
     * @param target
     *     登録・更新する健康情報
     */
    public void applyTo(HealthInfo target) {
        target.setBodyFatPercentage(bodyFatPercentage);
        target.setMuscleMass(muscleMass);
        target.setWaistCircumference(waistCircumference);
    }

    /**
     * 体脂肪量をkg単位で計算する。
     *
     * @param weight
     *     体重
     * @param percentage
     *     体脂肪率
     * @return 体脂肪量、算出できない場合はnull
     */
    public static BigDecimal fatMass(BigDecimal weight, BigDecimal percentage) {
        return weight == null || percentage == null ? null
                : weight.multiply(percentage).movePointLeft(2).setScale(3, RoundingMode.HALF_UP);
    }

    /**
     * 表示する体脂肪量との合計が体重になるように除脂肪体重を求める。
     *
     * @param weight
     *     体重
     * @param percentage
     *     体脂肪率
     * @return 除脂肪体重、算出できない場合はnull
     */
    public static BigDecimal leanMass(BigDecimal weight, BigDecimal percentage) {
        BigDecimal fat = fatMass(weight, percentage);
        return fat == null ? null : weight.subtract(fat);
    }

    /**
     * 未測定を補間せず、グラフと比較用の指標を同じ記録から計算する。
     *
     * @param weight
     *     同時に記録した体重
     * @return 指標名ごとの値
     */
    public java.util.Map<String, BigDecimal> metrics(BigDecimal weight) {
        LinkedHashMap<String, BigDecimal> values = new LinkedHashMap<>();
        values.put("bodyFatPercentage", bodyFatPercentage);
        values.put("muscleMass", muscleMass);
        values.put("waistCircumference", waistCircumference);
        values.put("bodyFatMass", fatMass(weight, bodyFatPercentage));
        values.put("leanBodyMass", leanMass(weight, bodyFatPercentage));
        return values;
    }

    @Override
    public String toString() {
        return "BodyComposition[****]";
    }

    /**
     * 小数点以下の桁あふれによるDBでの丸めを防ぐ。
     *
     * @param value
     *     任意の測定値
     * @return 未入力または格納可能な正数ならtrue
     */
    private static boolean valid(BigDecimal value) {
        return value == null || value.scale() >= 0 && value.scale() <= 3
                && value.signum() > 0 && value.compareTo(BigDecimal.valueOf(1000)) < 0;
    }
}
