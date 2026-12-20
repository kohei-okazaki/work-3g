package jp.co.ha.root.contents.inquiry.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.service.InquiryWorkflowService;
import jp.co.ha.root.contents.inquiry.request.InquiryEditApiRequest;
import jp.co.ha.root.contents.inquiry.service.InquiryEditApiService;

/**
 * 問い合わせ対応状況の更新リクエストの変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class InquiryEditApiServiceImpl implements InquiryEditApiService {

    /** 問い合わせの更新 */
    private final InquiryWorkflowService inquiryWorkflowService;

    /**
     * 問い合わせの更新を行う業務サービスを受け取る。
     *
     * @param inquiryWorkflowService
     *     問い合わせの更新
     */
    public InquiryEditApiServiceImpl(InquiryWorkflowService inquiryWorkflowService) {
        this.inquiryWorkflowService = inquiryWorkflowService;
    }

    @Override
    public boolean updateStatusById(Long seqInquiryMngId, InquiryEditApiRequest request) {
        return inquiryWorkflowService.respond(seqInquiryMngId, request.getStatus(), request.getSeqRootLoginInfoId());
    }
}
