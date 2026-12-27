package jp.co.ha.api.healthinfo.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.healthinfo.service.HealthInfoReferenceApiService;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 健康情報照会API<br>
 * 本人の健康情報を健康情報IDで検索し、削除されていない記録を1件返す。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/{seq_user_id}/healthinfo/{seq_health_info_id}")
public class HealthInfoReferenceApiController extends
        BaseAppApiController<HealthInfoReferenceApiRequest, HealthInfoReferenceApiResponse> {

    /** APIキーを照合して対象の健康情報を取得するサービス */
    private final HealthInfoReferenceApiService healthInfoReferenceApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param validator
     *     個別APIへ処理を渡す前にリクエストの検証制約を評価する処理
     * @param healthInfoReferenceApiService
     *     APIキーを照合して対象の健康情報を取得するサービス
     */
    public HealthInfoReferenceApiController(BeanValidator validator,
            HealthInfoReferenceApiService healthInfoReferenceApiService) {
        super(validator);
        this.healthInfoReferenceApiService = healthInfoReferenceApiService;
    }

    /**
     * パスと認証ヘッダーから照会要求を組み立て、入力検証と利用判定を経て健康情報を取得する。
     *
     * @param seqUserId
     *     所有者のユーザID
     * @param seqHealthInfoId
     *     取得対象の健康情報ID
     * @param apiKey
     *     要求ヘッダーに指定されたユーザのAPIキー
     * @return 取得した健康情報を含むHTTP 200の応答
     * @throws BaseException
     *     入力やAPIキーの検証、または健康情報の取得に失敗した場合
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<HealthInfoReferenceApiResponse> doGet(
            @PathVariable("seq_user_id") Long seqUserId,
            @PathVariable("seq_health_info_id") Long seqHealthInfoId,
            @RequestHeader(ApiConnectInfo.X_API_KEY) String apiKey) throws BaseException {

        HealthInfoReferenceApiRequest request = new HealthInfoReferenceApiRequest();
        request.setSeqHealthInfoId(seqHealthInfoId);

        super.validate(request, seqUserId, apiKey);

        HealthInfoReferenceApiResponse response = new HealthInfoReferenceApiResponse();
        healthInfoReferenceApiService.checkRequest(request);
        healthInfoReferenceApiService.execute(request, response);

        return ok(response);
    }

}
