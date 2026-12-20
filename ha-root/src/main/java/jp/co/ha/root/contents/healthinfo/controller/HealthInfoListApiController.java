package jp.co.ha.root.contents.healthinfo.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoListApiRequest;
import jp.co.ha.root.contents.healthinfo.response.HealthInfoListApiResponse;
import jp.co.ha.root.contents.healthinfo.service.HealthInfoListApiService;

/**
 * 健康情報一覧取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class HealthInfoListApiController extends
        BaseRootApiController<HealthInfoListApiRequest, HealthInfoListApiResponse> {

    /** 管理画面に返す健康情報とページ情報を用意するサービス */
    private final HealthInfoListApiService healthInfoListApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param healthInfoListApiService
     *     管理画面に返す健康情報とページ情報を用意するサービス
     */
    public HealthInfoListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, HealthInfoListApiService healthInfoListApiService) {
        super(applicationProperties, slack);
        this.healthInfoListApiService = healthInfoListApiService;
    }

    /**
     * 健康情報一覧取得
     *
     * @param request
     *     健康情報一覧取得APIリクエスト
     * @param page
     *     取得対象ページ
     * @return 健康情報一覧取得APIレスポンス
     */
    @GetMapping(value = "healthinfo")
    public ResponseEntity<HealthInfoListApiResponse> list(
            HealthInfoListApiRequest request,
            @RequestParam(name = "page", required = true, defaultValue = "0") @Decimal(min = "0", message = "page is positive") Integer page) {

        // ページング情報を取得(1ページあたりの表示件数はapplication-${env}.ymlより取得)
        Pageable pageable = PagingViewFactory.getPageable(page,
                applicationProperties.healthinfoPage());

        HealthInfoListApiResponse response = getSuccessResponse();
        response.setHealthInfoResponseList(healthInfoListApiService.getHealthInfoList(pageable));
        response.setPaging(healthInfoListApiService.getPagingView(pageable));

        return ResponseEntity.ok(response);
    }

    @Override
    protected HealthInfoListApiResponse getResponse() {
        return new HealthInfoListApiResponse();
    }

}
