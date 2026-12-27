package jp.co.ha.api.common;

import static jp.co.ha.common.exception.CommonErrorCode.VALIDATE_ERROR;

import org.springframework.http.ResponseEntity;

import jp.co.ha.business.api.healthinfoapp.request.BaseAppApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.validator.ValidateErrorResult;
import jp.co.ha.common.validator.ValidateErrorResult.ValidateError;
import jp.co.ha.common.web.controller.BaseController;

/**
 * 一般APIのコントローラにロガー、リクエストの入力検証と成功応答の生成を提供する。<br>
 * 操作ごとの利用判定や応答の組み立ては各機能が担当する。
 *
 * @param <Rq>
 *     コントローラが受け付けるリクエストの型
 * @param <Rs>
 *     コントローラが返すレスポンスの型
 * @version 1.0.0
 */
public abstract class BaseAppApiController<Rq extends BaseAppApiRequest, Rs extends BaseAppApiResponse>
        implements BaseController {

    /** 各コントローラのクラス名で記録するロガー */
    protected final Logger logger = LoggerFactory.getLogger(this.getClass());
    /** 個別APIへ処理を渡す前にリクエストの検証制約を評価する処理 */
    private final BeanValidator validator;

    /**
     * 一般APIのリクエストに適用するバリデータを受け取る。
     *
     * @param validator
     *     個別APIへ処理を渡す前にリクエストの検証制約を評価する処理
     */
    protected BaseAppApiController(BeanValidator validator) {
        this.validator = validator;
    }

    /**
     * パスとヘッダーから利用者と認証情報を確定し、利用判定に先立って入力を検証する。
     *
     * @param request
     *     操作別のリクエスト
     * @param seqUserId
     *     パスで指定された一般利用者ID
     * @param apiKey
     *     ヘッダーで提示されたAPIキー
     * @throws ApiException
     *     入力が制約を満たさない場合
     */
    protected void validate(Rq request, Long seqUserId, String apiKey) throws ApiException {
        request.setSeqUserId(seqUserId);
        request.setApiKey(apiKey);
        validate(request);
    }

    /**
     * リクエストを検証し、先頭の検証エラーをAPI例外に変換する。
     *
     * @param request
     *     パスの利用者IDとヘッダーのAPIキーを設定した要求
     * @throws ApiException
     *     入力が制約を満たさない場合
     */
    protected void validate(Rq request) throws ApiException {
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

    /**
     * 各APIに対応するレスポンスをHTTP 200で返す。
     *
     * @param response
     *     Serviceが組み立てた処理結果
     * @return 操作別の正常応答
     */
    protected ResponseEntity<Rs> ok(Rs response) {
        return ResponseEntity.ok(response);
    }

}
