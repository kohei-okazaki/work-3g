package jp.co.ha.batch.healthInfoFileRegist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import jakarta.validation.Validation;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.validator.BeanValidator;

/**
 * ファイル検証でAPIキーを除外し、他の入力のエラーを通知することを確認する。
 *
 * @version 1.0.0
 */
public class HealthInfoFileRegistProcessorTest {

    /**
     * APIキーを後で設定できるように、未設定の登録要求を受け付けることを確認する。
     *
     * @throws Exception
     *     ファイルの入力検証が失敗した場合
     */
    @Test
    void acceptsRequestBeforeApiKeyIsSet() throws Exception {
        var item = new HealthInfoRegistApiRequest();
        item.setSeqUserId(1L);
        item.setHeight(new BigDecimal("170.5"));
        item.setWeight(new BigDecimal("63.5"));

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var processor = new HealthInfoFileRegistProcessor(new BeanValidator(factory.getValidator()));
            assertSame(item, processor.process(item));
        }
    }

    /** 複数のエラーがある場合も、身長の違反を既存の例外形式で報告する。 */
    @Test
    void rejectsFirstInvalidInput() {
        var item = new HealthInfoRegistApiRequest();
        item.setHeight(new BigDecimal("-1"));

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var processor = new HealthInfoFileRegistProcessor(new BeanValidator(factory.getValidator()));
            var error = assertThrows(BusinessException.class, () -> processor.process(item));
            assertEquals(CommonErrorCode.VALIDATE_ERROR, error.getErrorCode());
            assertEquals("heightが数値でありません, height=-1", error.getDetail());
        }
    }
}
