package jp.co.ha.root.contents.inquiry.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.service.InquiryWorkflowService;

/**
 * 問い合わせ通知用の件数取得。
 *
 * @version 1.0.0
 */
@Service
public class InquiryNoticeApiService {

    /** 問い合わせの集計 */
    private final InquiryWorkflowService inquiryWorkflowService;

    /**
     * 問い合わせの集計を行う業務サービスを受け取る。
     *
     * @param inquiryWorkflowService
     *     問い合わせの集計
     */
    public InquiryNoticeApiService(InquiryWorkflowService inquiryWorkflowService) {
        this.inquiryWorkflowService = inquiryWorkflowService;
    }

    /**
     * 指定された問い合わせステータスの問い合わせ情報の件数を返す
     *
     * @param status
     *     問い合わせステータス
     * @return 件数
     */
    public long countByStatus(String status) {
        return inquiryWorkflowService.countByStatus(status);
    }
}
