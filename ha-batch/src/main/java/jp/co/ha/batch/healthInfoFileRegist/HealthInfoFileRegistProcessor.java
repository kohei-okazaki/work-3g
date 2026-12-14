package jp.co.ha.batch.healthInfoFileRegist;

import static jp.co.ha.common.exception.CommonErrorCode.VALIDATE_ERROR;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.validator.ValidateErrorResult;
import jp.co.ha.common.validator.ValidateErrorResult.ValidateError;

/**
 * APIキーを除く登録要求の入力項目を検証する。
 *
 * @version 1.0.0
 */
@Component
@StepScope
public class HealthInfoFileRegistProcessor
        implements ItemProcessor<HealthInfoRegistApiRequest, HealthInfoRegistApiRequest> {

    /** API送信前にファイル入力の制約を検証するバリデーター。 */
    private final BeanValidator validator;

    /**
     * ファイルから変換した登録要求の検証に使うバリデーターを受け取る。
     *
     * @param validator
     *     妥当性チェック
     */
    public HealthInfoFileRegistProcessor(
            BeanValidator validator) {
        this.validator = validator;
    }

    @Override
    public HealthInfoRegistApiRequest process(HealthInfoRegistApiRequest item)
            throws Exception {

        // APIキーは後続のAPI通信時に設定する。
        ValidateErrorResult result = validator.validate(item, "apiKey");
        if (result.hasError()) {
            ValidateError error = result.getFirst();
            throw new BusinessException(VALIDATE_ERROR,
                    error.message() + ", " + error.name() + "=" + error.value());
        }

        return item;
    }

}
