package jp.co.ha.api.healthinfo.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.healthinfo.service.HealthInfoRegistApiService;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 指定されたユーザの健康情報を登録するAPIを公開する。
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
     * パスと認証ヘッダーの値を登録要求に補い、検証して健康情報を登録する。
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

        request.setSeqUserId(seqUserId);
        request.setApiKey(apiKey);

        super.validate(request);

        HealthInfoRegistApiResponse response = new HealthInfoRegistApiResponse();

        this.accept(request, response);

        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @Override
    public void accept(HealthInfoRegistApiRequest request,
            HealthInfoRegistApiResponse response) throws BaseException {

        healthInfoRegistApiService.checkRequest(request);

        healthInfoRegistApiService.execute(request, response);

    }

}
