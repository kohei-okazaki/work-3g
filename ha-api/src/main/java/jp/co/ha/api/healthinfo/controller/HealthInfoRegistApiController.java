package jp.co.ha.api.healthinfo.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.healthinfo.service.HealthInfoRegistApiService;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 健康情報登録API<br>
 * 身長と体重からBMIと標準体重を計算し、健康情報を登録する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}/healthinfo")
public class HealthInfoRegistApiController extends
        BaseAppApiController<HealthInfoRegistApiRequest, HealthInfoRegistApiResponse> {

    /** APIキーを照合して健康情報を登録するサービス */
    private final HealthInfoRegistApiService healthInfoRegistApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param validator
     *     個別APIへ処理を渡す前にリクエストの検証制約を評価する処理
     * @param healthInfoRegistApiService
     *     APIキーを照合して健康情報を登録するサービス
     */
    public HealthInfoRegistApiController(BeanValidator validator,
            HealthInfoRegistApiService healthInfoRegistApiService) {
        super(validator);
        this.healthInfoRegistApiService = healthInfoRegistApiService;
    }

    /**
     * パスと認証ヘッダーの値を登録要求に補い、入力検証と利用判定を経て健康情報を登録する。
     *
     * @param seqUserId
     *     登録者のユーザID
     * @param apiKey
     *     要求ヘッダーに指定されたユーザのAPIキー
     * @param request
     *     身長や体重などの登録項目を含む要求本文
     * @return 登録結果を含むHTTP 200の応答
     * @throws BaseException
     *     入力やAPIキーの検証、または健康情報の登録に失敗した場合
     */
    @PostMapping(produces = { MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<HealthInfoRegistApiResponse> doPost(
            @PathVariable("seq_user_id") Long seqUserId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey,
            @RequestBody HealthInfoRegistApiRequest request) throws BaseException {

        super.validate(request, seqUserId, apiKey);

        HealthInfoRegistApiResponse response = new HealthInfoRegistApiResponse();
        healthInfoRegistApiService.checkRequest(request);
        healthInfoRegistApiService.execute(request, response);

        return ok(response);
    }

}
