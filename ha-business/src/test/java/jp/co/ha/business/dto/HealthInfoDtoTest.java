package jp.co.ha.business.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanWrapperImpl;

import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 登録入力の数値精度と詳細表示へ渡すデータのプロパティ名を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoDtoTest {

    /**
     * 登録入力の身長と体重の小数精度が保持されることを検証する。
     */
    @Test
    void retainsRegistrationMeasurementsWithTheirPrecision() {
        var input = new HealthInfoDto(new BigDecimal("171.50"), new BigDecimal("63.20"));

        assertEquals(new BigDecimal("171.50"), input.height());
        assertEquals(new BigDecimal("63.20"), input.weight());
    }

    /**
     * 健康情報の測定値と識別子が詳細表示用Beanへ正しくコピーされることを検証する。
     */
    @Test
    void exposesDetailFieldsForViewBinding() {
        var entity = new HealthInfo();
        entity.setSeqHealthInfoId(9L);
        entity.setSeqUserId(8L);
        entity.setHeight(new BigDecimal("171.50"));
        entity.setWeight(new BigDecimal("63.20"));
        entity.setBmi(new BigDecimal("21.50"));
        entity.setStandardWeight(new BigDecimal("64.70"));
        entity.setSeqBmiRangeMtId(3L);
        var dto = new HealthInfoRefDetailDto();
        BeanUtil.copy(entity, dto, "healthInfoRegDate");
        dto.setHealthInfoRegDate("2026/05/04 03:02:01");
        dto.setOverWeightStatus("20");

        var view = new BeanWrapperImpl(dto);
        assertEquals(9L, view.getPropertyValue("seqHealthInfoId"));
        assertEquals(8L, view.getPropertyValue("seqUserId"));
        assertEquals(new BigDecimal("63.20"), view.getPropertyValue("weight"));
        assertEquals(new BigDecimal("21.50"), view.getPropertyValue("bmi"));
        assertEquals(3L, view.getPropertyValue("seqBmiRangeMtId"));
        assertEquals("2026/05/04 03:02:01", view.getPropertyValue("healthInfoRegDate"));
        assertEquals("20", view.getPropertyValue("overWeightStatus"));
    }
}
