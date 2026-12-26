package jp.co.ha.api.healthinfo.controller;

import static jp.co.ha.common.exception.CommonErrorCode.VALIDATE_ERROR;

import jp.co.ha.business.api.healthinfoapp.request.BaseAppApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.ThrowableBiConsumer;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.validator.ValidateErrorResult;
import jp.co.ha.common.validator.ValidateErrorResult.ValidateError;
import jp.co.ha.common.web.controller.BaseController;

/**
 * 健康管理APIのコントローラにリクエストの共通検証を提供する。<br>
 * URIとHTTPメソッドの割り当ては継承先の{@code @RequestMapping}などで定義する。
 *
 * @param <Rq>
 *     リクエスト
 * @param <Rs>
 *     レスポンス
 * @version 1.0.0
 */
public abstract class BaseAppApiController<Rq extends BaseAppApiRequest, Rs extends BaseAppApiResponse>
        implements ThrowableBiConsumer<Rq, Rs>, BaseController {

    /** 入出力の検証結果を記録するロガー */
    protected final Logger logger = LoggerFactory.getLogger(this.getClass());
    /** 個別APIへ処理を渡す前にリクエストの検証制約を評価する処理 */
    private final BeanValidator validator;

    /**
     * 健康管理 API のリクエストを検証するための依存関係を初期化する。
     *
     * @param validator
     *     個別APIへ処理を渡す前にリクエストの検証制約を評価する処理
     */
    protected BaseAppApiController(BeanValidator validator) {
        this.validator = validator;
    }

    /**
     * リクエストを検証し、先頭の検証エラーをAPI例外に変換する。
     *
     * @param request
     *     リクエスト
     * @throws BaseException
     *     妥当性チェックエラーが発生した場合
     */
    protected void validate(Rq request) throws BaseException {
        ValidateErrorResult result = validator.validate(request);
        if (result.hasError()) {
            ValidateError error = result.getFirst();
            // エラー詳細は応答とログの両方で使用されるため、認証ヘッダーを転記しない。
            if ("apiKey".equals(error.name())) {
                throw new ApiException(VALIDATE_ERROR, error.message());
            }
            throw new ApiException(VALIDATE_ERROR,
                    error.message() + " " + error.name() + "=" + error.value());
        }
    }

}
