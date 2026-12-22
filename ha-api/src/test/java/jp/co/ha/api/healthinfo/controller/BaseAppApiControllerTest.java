package jp.co.ha.api.healthinfo.controller;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.validator.BeanValidator;

/**
 * アプリAPIの基底コントローラによる入力検証とエラーコードへの変換を検証する。
 *
 * @version 1.0.0
 */
public class BaseAppApiControllerTest {

    /** このテストの検証に使うファクトリー。 */
    private ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

    /** テスト実行後にバリデーションのリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /**
     * 一般利用者と健康情報IDの必須条件を満たした照会入力を通すことを検証する。
     */
    @Test
    void acceptsCompleteReferenceRequest() {
        var request = new HealthInfoReferenceApiRequest();
        request.setSeqUserId(19L);
        request.setApiKey("a".repeat(64));
        request.setSeqHealthInfoId(72L);

        assertDoesNotThrow(() -> controller().validate(request));
    }

    /**
     * 健康情報IDが未指定の場合に共通のAPI入力エラーを返すことを検証する。
     */
    @Test
    void rejectsReferenceWithoutHealthRecordId() {
        var request = new HealthInfoReferenceApiRequest();
        request.setSeqUserId(19L);
        request.setApiKey("a".repeat(64));

        ApiException error = assertThrows(ApiException.class,
                () -> controller().validate(request));

        assertEquals(CommonErrorCode.VALIDATE_ERROR, error.getErrorCode());
    }

    /** 不正な認証ヘッダーを例外・応答の詳細に残さない。 */
    @Test
    void hidesRejectedKey() {
        var request = new HealthInfoReferenceApiRequest();
        request.setSeqUserId(19L);
        request.setSeqHealthInfoId(72L);
        request.setApiKey("invalid-fixture");
        ApiException error = assertThrows(ApiException.class, () -> controller().validate(request));
        assertEquals(CommonErrorCode.VALIDATE_ERROR, error.getErrorCode());
        assertFalse(error.getDetail().contains(request.getApiKey()));
    }

    /**
     * 業務処理を伴わない基底クラスの検証用コントローラを作る。
     *
     * @return アプリの標準バリデータを設定したコントローラ
     */
    private BaseAppApiController<HealthInfoReferenceApiRequest, HealthInfoReferenceApiResponse> controller() {
        return new ReferenceController(
                new BeanValidator(validatorFactory.getValidator()));
    }

    /**
     * 照会入力を基底クラスに渡すための最小のコントローラ。
     *
     * @version 1.0.0
     */
    public static class ReferenceController
            extends
            BaseAppApiController<HealthInfoReferenceApiRequest, HealthInfoReferenceApiResponse> {

        /**
         * テスト対象の基底クラスに入力バリデーターを渡す。
         *
         * @param validator
         *     リクエストの検証に使用するバリデーター
         */
        public ReferenceController(BeanValidator validator) {
            super(validator);
        }

        @Override
        public void accept(HealthInfoReferenceApiRequest request,
                HealthInfoReferenceApiResponse response) {
        }
    }
}
