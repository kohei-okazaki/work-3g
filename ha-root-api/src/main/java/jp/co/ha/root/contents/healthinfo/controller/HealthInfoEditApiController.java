package jp.co.ha.root.contents.healthinfo.controller;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;
import jp.co.ha.root.contents.healthinfo.response.HealthInfoEditApiResponse;
import jp.co.ha.root.contents.healthinfo.service.HealthInfoEditApiService;

/**
 * 健康情報編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class HealthInfoEditApiController extends
        BaseRootApiController<HealthInfoEditApiRequest, HealthInfoEditApiResponse> {

    /** 健康情報の編集 */
    private final HealthInfoEditApiService healthInfoEditApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param healthInfoEditApiService
     *     健康情報の編集
     */
    public HealthInfoEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            HealthInfoEditApiService healthInfoEditApiService) {
        super(applicationProperties, slack);
        this.healthInfoEditApiService = healthInfoEditApiService;
    }

    /**
     * 健康情報編集
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param request
     *     健康情報編集APIリクエスト
     * @return 健康情報編集APIレスポンス
     * @throws BaseException
     *     API呼び出しに失敗した場合
     */
    @PutMapping(value = "healthinfo/{seq_health_info_id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<HealthInfoEditApiResponse> edit(
            @PathVariable(name = "seq_health_info_id", required = true) Long seqHealthInfoId,
            @Valid @RequestBody HealthInfoEditApiRequest request) throws BaseException {
        if (!healthInfoEditApiService.edit(seqHealthInfoId, request)) {
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("health_info is not found"));
        }
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected HealthInfoEditApiResponse getResponse() {
        return new HealthInfoEditApiResponse();
    }

}
