package jp.co.ha.batch.healthInfoFileRegist;

import static jp.co.ha.common.exception.CommonErrorCode.*;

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

    /** 妥当性チェック */
    private BeanValidator<HealthInfoRegistApiRequest> validator;

    /**
     * ファイルから変換した登録要求の検証に使うバリデーターを受け取る。
     *
     * @param validator
     *     妥当性チェック
     */
    public HealthInfoFileRegistProcessor(
            BeanValidator<HealthInfoRegistApiRequest> validator) {
        this.validator = validator;
    }

    @Override
    public HealthInfoRegistApiRequest process(HealthInfoRegistApiRequest item)
            throws Exception {

        ValidateErrorResult result = validator.validate(item);

        for (ValidateError error : result.getErrorList()) {

            if ("apiKey".equals(error.name())) {
                // APIキーの設定はAPI通信時に行うため、ここでスルーして次ループへ
                continue;
            }

            // 妥当性チェックエラーの場合
            throw new BusinessException(VALIDATE_ERROR,
                    error.message() + ", " + error.name() + "=" + error.value());
        }

        return item;
    }

}
