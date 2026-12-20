package jp.co.ha.root.contents.inquiry.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.inquiry.request.InquiryNoticeApiRequest;
import jp.co.ha.root.contents.inquiry.response.InquiryListNoticeResponse;
import jp.co.ha.root.contents.inquiry.service.InquiryNoticeApiService;

/**
 * 問い合わせ情報通知APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class InquiryNoticeApiController extends
        BaseRootApiController<InquiryNoticeApiRequest, InquiryListNoticeResponse> {

    /** 指定された対応状況に該当する問い合わせの件数を取得するサービス */
    private final InquiryNoticeApiService inquiryNoticeApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param inquiryNoticeApiService
     *     指定された対応状況に該当する問い合わせの件数を取得するサービス
     */
    public InquiryNoticeApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, InquiryNoticeApiService inquiryNoticeApiService) {
        super(applicationProperties, slack);
        this.inquiryNoticeApiService = inquiryNoticeApiService;
    }

    /**
     * 問い合わせ情報通知
     *
     * @param request
     *     問い合わせ情報通知APIリクエスト
     * @param status
     *     ステータス（未指定の場合、00：未対応）
     * @return 問い合わせ情報通知APIレスポンス
     */
    @GetMapping(value = "inquiry/notice")
    public ResponseEntity<InquiryListNoticeResponse> notice(
            InquiryNoticeApiRequest request,
            @RequestParam(name = "status", required = true, defaultValue = "00") String status) {

        InquiryListNoticeResponse response = getSuccessResponse();
        response.setCount(inquiryNoticeApiService.countByStatus(status));
        return ResponseEntity.ok(response);
    }

    @Override
    protected InquiryListNoticeResponse getResponse() {
        return new InquiryListNoticeResponse();
    }

}
