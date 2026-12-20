package jp.co.ha.business.inquiry.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.inquiry.service.InquiryManagementService.Status;
import jp.co.ha.business.inquiry.service.InquiryWorkflowService;
import jp.co.ha.common.exception.BaseException;

/**
 * 問い合わせの受付と管理者対応の実装。
 *
 * @version 1.0.0
 */
@Service
public class InquiryWorkflowServiceImpl implements InquiryWorkflowService {

    /** 問い合わせの登録、取得、通知 */
    private final InquiryManagementService inquiries;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiries
     *     問い合わせの登録、取得、通知
     */
    public InquiryWorkflowServiceImpl(InquiryManagementService inquiries) {
        this.inquiries = inquiries;
    }

    @Override
    public void submit(InquiryDto dto) throws BaseException {
        inquiries.regist(dto);
        inquiries.sendMail();
    }

    @Override
    public boolean respond(Long id, Status status, Long responder) {
        if (!inquiries.isExistBySeqInquiryMngId(id)) {
            return false;
        }
        inquiries.updateStatusById(id, status, responder);
        return true;
    }

    @Override
    public long countByStatus(String code) {
        Status status = Status.of(code);
        return inquiries.countByStatus(status == null ? Status.NOT_STARTED : status);
    }
}
