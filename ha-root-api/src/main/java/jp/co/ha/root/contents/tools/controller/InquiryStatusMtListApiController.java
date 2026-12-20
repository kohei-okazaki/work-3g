package jp.co.ha.root.contents.tools.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.tools.request.InquiryStatusMtListApiRequest;
import jp.co.ha.root.contents.tools.response.InquiryStatusMtListApiResponse;
import jp.co.ha.root.contents.tools.service.InquiryStatusMtListApiService;

/**
 * 問い合わせステータスマスタリスト取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class InquiryStatusMtListApiController extends
        BaseRootApiController<InquiryStatusMtListApiRequest, InquiryStatusMtListApiResponse> {

    /** 選択肢の取得 */
    private final InquiryStatusMtListApiService inquiryStatusMtListApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param inquiryStatusMtListApiService
     *     選択肢の取得
     */
    public InquiryStatusMtListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            InquiryStatusMtListApiService inquiryStatusMtListApiService) {
        super(applicationProperties, slack);
        this.inquiryStatusMtListApiService = inquiryStatusMtListApiService;
    }

    /**
     * 問い合わせステータスマスタリスト取得
     *
     * @param request
     *     問い合わせステータスマスタリスト取得APIリクエスト
     * @return 問い合わせステータスマスタリスト取得APIレスポンス
     */
    @GetMapping(value = "inquiry/status")
    public ResponseEntity<InquiryStatusMtListApiResponse> get(
            InquiryStatusMtListApiRequest request) {
        InquiryStatusMtListApiResponse response = getSuccessResponse();
        inquiryStatusMtListApiService.statuses(response);
        return ResponseEntity.ok(response);
    }

    @Override
    protected InquiryStatusMtListApiResponse getResponse() {
        return new InquiryStatusMtListApiResponse();
    }

}
