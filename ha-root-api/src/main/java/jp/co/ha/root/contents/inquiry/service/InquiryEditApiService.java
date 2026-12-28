package jp.co.ha.root.contents.inquiry.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.service.InquiryWorkflowService;
import jp.co.ha.root.contents.inquiry.request.InquiryEditApiRequest;

/**
 * 問い合わせ対応状況の更新リクエストの変換。
 *
 * @version 1.0.0
 */
@Service
public class InquiryEditApiService {

    /** 問い合わせの更新 */
    private final InquiryWorkflowService inquiryWorkflowService;

    /**
     * 問い合わせの更新を行う業務サービスを受け取る。
     *
     * @param inquiryWorkflowService
     *     問い合わせの更新
     */
    public InquiryEditApiService(InquiryWorkflowService inquiryWorkflowService) {
        this.inquiryWorkflowService = inquiryWorkflowService;
    }

    /**
     * 指定された問い合わせIDの問い合わせ情報を更新する
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @param request
     *     リクエスト情報
     * @return 更新した場合は true
     */
    public boolean updateStatusById(Long seqInquiryMngId, InquiryEditApiRequest request) {
        return inquiryWorkflowService.respond(seqInquiryMngId, request.getStatus(), request.getSeqRootLoginInfoId());
    }
}
