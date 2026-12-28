package jp.co.ha.business.healthinfo.dto;

import java.math.BigDecimal;

import jp.co.ha.business.dto.BodyComposition;

/**
 * 健康情報DTO
 *
 * @param height
 *     身長
 * @param weight
 *     体重
 * @param composition
 *     体組成
 * @version 1.0.0
 */
public record HealthInfoDto(
        BigDecimal height,
        BigDecimal weight,
        BodyComposition composition) {

    /**
     * 任意項目のない記録を作成する。
     *
     * @param height
     *     身長
     * @param weight
     *     体重
     */
    public HealthInfoDto(BigDecimal height, BigDecimal weight) {
        this(height, weight, new BodyComposition(null, null, null));
    }

    @Override
    public String toString() {
        return "HealthInfoDto[****]";
    }
}
