package jp.co.ha.api.common;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.business.api.healthinfoapp.request.BaseAppApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.ExerciseListApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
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
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    /** 機能に依存せず共通の入力検証だけを実行する。 */
    private final BaseAppApiController<BaseAppApiRequest, BaseAppApiResponse> controller =
            new BaseAppApiController<>(new BeanValidator(validatorFactory.getValidator())) { };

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

        assertDoesNotThrow(() -> controller.validate(request));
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
                () -> controller.validate(request));

        assertEquals(CommonErrorCode.VALIDATE_ERROR, error.getErrorCode());
        assertEquals("seq_health_info_idが未設定です seqHealthInfoId=", error.getDetail());
    }

    /** 不正な認証ヘッダーを例外・応答の詳細に残さない。 */
    @Test
    void hidesRejectedKey() {
        var request = new HealthInfoReferenceApiRequest();
        request.setSeqUserId(19L);
        request.setSeqHealthInfoId(72L);
        request.setApiKey("invalid-fixture");
        ApiException error = assertThrows(ApiException.class, () -> controller.validate(request));
        assertEquals(CommonErrorCode.VALIDATE_ERROR, error.getErrorCode());
        assertEquals("apiKeyが64byteではありません", error.getDetail());
        assertFalse(error.getDetail().contains(request.getApiKey()));
    }

    /** 運動の利用判定用リクエストでも、空白だけのキーには長さより必須のエラーを優先する。 */
    @Test
    void rejectsBlankWorkoutKey() {
        var request = new ExerciseListApiRequest();
        ApiException error = assertThrows(ApiException.class, () -> controller.validate(request, 19L, " "));
        assertEquals(CommonErrorCode.VALIDATE_ERROR, error.getErrorCode());
        assertEquals("apiKeyが未指定です", error.getDetail());
    }

    /** 利用者IDがない場合はAPIキーを開示せず、利用者IDの入力エラーを返す。 */
    @Test
    void requiresUserId() {
        var request = new HealthInfoReferenceApiRequest();
        request.setSeqHealthInfoId(72L);
        request.setApiKey("a".repeat(64));
        ApiException error = assertThrows(ApiException.class, () -> controller.validate(request));
        assertEquals(CommonErrorCode.VALIDATE_ERROR, error.getErrorCode());
        assertEquals("seqUserIdが未指定です seqUserId=", error.getDetail());
    }
}
