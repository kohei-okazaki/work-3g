package jp.co.ha.root.contents.healthcheck.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.healthcheck.request.HealthCheckApiRequest;
import jp.co.ha.root.contents.healthcheck.response.HealthCheckApiResponse;

/**
 * ヘルスチェックAPIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class HealthCheckApiController
        extends BaseRootApiController<HealthCheckApiRequest, HealthCheckApiResponse> {

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     */
    public HealthCheckApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack) {
        super(applicationProperties, slack);
    }

    /**
     * ヘルスチェック
     *
     * @param request
     *     ヘルスチェックAPIリクエスト
     * @return ヘルスチェックAPIレスポンス
     */
    @GetMapping(value = "healthcheck")
    public ResponseEntity<HealthCheckApiResponse> index(HealthCheckApiRequest request) {
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected HealthCheckApiResponse getResponse() {
        return new HealthCheckApiResponse();
    }

}
