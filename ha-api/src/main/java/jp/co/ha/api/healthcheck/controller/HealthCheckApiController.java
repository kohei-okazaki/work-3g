package jp.co.ha.api.healthcheck.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.healthinfoapp.controller.BaseAppApiController;
import jp.co.ha.business.api.healthinfoapp.request.HealthCheckApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthCheckApiResponse;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;

/**
 * 健康管理APIの稼働確認用エンドポイントを公開する。
 *
 * @version 1.0.0
 */
@RestController
@RequestMapping(value = "/api/healthcheck")
public class HealthCheckApiController
        extends BaseAppApiController<HealthCheckApiRequest, HealthCheckApiResponse> {

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param validator
     *     個別APIへ処理を渡す前にリクエストの検証制約を評価する処理
     */
    public HealthCheckApiController(BeanValidator<HealthCheckApiRequest> validator) {
        super(validator);
    }

    /**
     * サービスの稼働確認に対して成功応答を返す。
     *
     * @return HTTP 200のヘルスチェック応答
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<HealthCheckApiResponse> doGet() {
        HealthCheckApiResponse response = new HealthCheckApiResponse();
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @Override
    @Deprecated
    public void accept(HealthCheckApiRequest request, HealthCheckApiResponse response)
            throws BaseException {
        // ヘルスチェックAPIではリクエストを受け付けてそのまま返却するだけ
    }
}
