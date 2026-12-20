package jp.co.ha.root.contents.inquiry.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.service.InquiryWorkflowService;
import jp.co.ha.root.contents.inquiry.service.InquiryNoticeApiService;

/**
 * 問い合わせ通知用の件数取得の実装。
 *
 * @version 1.0.0
 */
@Service
public class InquiryNoticeApiServiceImpl implements InquiryNoticeApiService {

    /** 問い合わせの集計 */
    private final InquiryWorkflowService inquiryWorkflowService;

    /**
     * 問い合わせの集計を行う業務サービスを受け取る。
     *
     * @param inquiryWorkflowService
     *     問い合わせの集計
     */
    public InquiryNoticeApiServiceImpl(InquiryWorkflowService inquiryWorkflowService) {
        this.inquiryWorkflowService = inquiryWorkflowService;
    }

    @Override
    public long countByStatus(String status) {
        return inquiryWorkflowService.countByStatus(status);
    }
}
