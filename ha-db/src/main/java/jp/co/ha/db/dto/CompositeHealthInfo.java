package jp.co.ha.db.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Mask;

/**
 * 健康情報とBMI範囲の取得結果。
 *
 * @param seqHealthInfoId
 *     健康情報ID
 * @param seqUserId
 *     ユーザID
 * @param height
 *     身長
 * @param weight
 *     体重
 * @param bmi
 *     身長と体重から算出した体格指数（BMI）。
 * @param standardWeight
 *     標準体重
 * @param healthInfoRegDate
 *     健康情報作成日時
 * @param seqBmiRangeMtId
 *     BMI範囲マスタID
 * @param rangeMin
 *     範囲下限
 * @param rangeMax
 *     範囲上限
 * @param overWeightStatus
 *     肥満度ステータス
 * @param bodyFatPercentage
 *     体脂肪率
 * @param muscleMass
 *     筋肉量
 * @param waistCircumference
 *     腹囲
 * @version 1.0.0
 */
@Entity
public record CompositeHealthInfo(
        Long seqHealthInfoId,
        @Mask Long seqUserId,
        @Mask BigDecimal height,
        @Mask BigDecimal weight,
        @Mask BigDecimal bmi,
        @Mask BigDecimal standardWeight,
        @Mask LocalDateTime healthInfoRegDate,
        @Mask Long seqBmiRangeMtId,
        @Mask Integer rangeMin,
        @Mask Integer rangeMax,
        @Mask String overWeightStatus,
        @Mask BigDecimal bodyFatPercentage,
        @Mask BigDecimal muscleMass,
        @Mask BigDecimal waistCircumference) implements Serializable {

    /** ログに項目の値が展開されるのを防ぐ。 */
    @Override
    public String toString() {
        return "CompositeHealthInfo[****]";
    }
}
