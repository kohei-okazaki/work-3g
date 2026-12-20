package jp.co.ha.root.contents.inquiry.controller;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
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
import jp.co.ha.root.contents.inquiry.request.InquiryEditApiRequest;
import jp.co.ha.root.contents.inquiry.response.InquiryEditApiResponse;
import jp.co.ha.root.contents.inquiry.service.InquiryEditApiService;

/**
 * 問い合わせ情報編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class InquiryEditApiController
        extends BaseRootApiController<InquiryEditApiRequest, InquiryEditApiResponse> {

    /** 問い合わせの存在を確認し、対応状況を更新するサービス */
    private final InquiryEditApiService inquiryEditApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param inquiryEditApiService
     *     問い合わせの存在を確認し、対応状況を更新するサービス
     */
    public InquiryEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, InquiryEditApiService inquiryEditApiService) {
        super(applicationProperties, slack);
        this.inquiryEditApiService = inquiryEditApiService;
    }

    /**
     * 問い合わせ情報編集
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @param request
     *     問い合わせ情報編集APIリクエスト
     * @return 問い合わせ情報編集APIレスポンス
     * @throws BaseException
     *     API呼び出しに失敗した場合
     */
    @PreAuthorize("#p1.seqRootLoginInfoId.toString() == authentication.name")
    @PutMapping(value = "inquiry/{seq_inquriy_mng_id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<InquiryEditApiResponse> edit(
            @PathVariable(name = "seq_inquriy_mng_id", required = true) Long seqInquiryMngId,
            @Valid @RequestBody InquiryEditApiRequest request) throws BaseException {

        if (!inquiryEditApiService.updateStatusById(seqInquiryMngId, request)) {
            // 問い合わせIDがDBに存在しない場合
            return ResponseEntity.badRequest()
                    .body(getErrorResponse(
                            "inquriy_management is not found. seq_inquriy_mng_id="
                                    + seqInquiryMngId));
        }

        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected InquiryEditApiResponse getResponse() {
        return new InquiryEditApiResponse();
    }

}
