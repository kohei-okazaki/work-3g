package jp.co.ha.root.contents.inquiry.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.inquiry.request.InquiryListApiRequest;
import jp.co.ha.root.contents.inquiry.response.InquiryListApiResponse;
import jp.co.ha.root.contents.inquiry.service.InquiryListApiService;

/**
 * 問い合わせ情報一覧取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class InquiryListApiController
        extends BaseRootApiController<InquiryListApiRequest, InquiryListApiResponse> {

    /** 問い合わせ一覧とページ情報を管理画面に提供するサービス */
    private final InquiryListApiService inquiryListApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param inquiryListApiService
     *     問い合わせ一覧とページ情報を管理画面に提供するサービス
     */
    public InquiryListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, InquiryListApiService inquiryListApiService) {
        super(applicationProperties, slack);
        this.inquiryListApiService = inquiryListApiService;
    }

    /**
     * 問い合わせ情報一覧取得
     *
     * @param request
     *     問い合わせ情報一覧取得APIリクエスト
     * @param page
     *     ページ
     * @return 問い合わせ情報一覧取得APIレスポンス
     * @throws BaseException
     *     レスポンスの生成に失敗した場合
     */
    @GetMapping(value = "inquiry")
    public ResponseEntity<InquiryListApiResponse> list(InquiryListApiRequest request,
            @RequestParam(name = "page", required = true, defaultValue = "0") @Decimal(min = "0", message = "page is positive") Integer page)
            throws BaseException {

        // ページング情報を取得(1ページあたりの表示件数はapplication-${env}.ymlより取得)
        Pageable pageable = PagingViewFactory.getPageable(page,
                applicationProperties.inquiryPage());

        InquiryListApiResponse response = getSuccessResponse();
        response.setInquiryList(inquiryListApiService.getInquiryList(pageable));
        response.setPaging(inquiryListApiService.getPagingView(pageable));

        return ResponseEntity.ok(response);
    }

    @Override
    protected InquiryListApiResponse getResponse() {
        return new InquiryListApiResponse();
    }

}
