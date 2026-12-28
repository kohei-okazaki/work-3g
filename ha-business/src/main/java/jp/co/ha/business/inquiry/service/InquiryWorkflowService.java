package jp.co.ha.business.inquiry.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.business.inquiry.service.InquiryManagementService.Status;
import jp.co.ha.common.exception.BaseException;

/**
 * 問い合わせの受付と管理者対応。
 *
 * @version 1.0.0
 */
@Service
public class InquiryWorkflowService {

    /** 問い合わせの登録、取得、通知 */
    private final InquiryManagementService inquiryManagementService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiryManagementService
     *     問い合わせの登録、取得、通知
     */
    public InquiryWorkflowService(InquiryManagementService inquiryManagementService) {
        this.inquiryManagementService = inquiryManagementService;
    }

    /**
     * 問い合わせを登録し、登録に成功した場合に担当者へメールを送る。
     *
     * @param dto
     *     問い合わせ内容
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void submit(InquiryDto dto) throws BaseException {
        inquiryManagementService.regist(dto);
        inquiryManagementService.sendMail();
    }

    /**
     * 存在する問い合わせの状態と応答者を更新する。
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @param status
     *     対応状態
     * @param seqRootLoginInfoId
     *     対応者ログイン情報IDに設定する管理者サイトユーザログイン情報ID
     * @return 更新した場合は true
     */
    public boolean respond(Long seqInquiryMngId, Status status, Long seqRootLoginInfoId) {
        if (!inquiryManagementService.isExistBySeqInquiryMngId(seqInquiryMngId)) {
            return false;
        }
        inquiryManagementService.updateStatusById(seqInquiryMngId, status, seqRootLoginInfoId);
        return true;
    }

    /**
     * 指定した状態の件数を数え、未定義のコードは未対応として扱う。
     *
     * @param code
     *     対応状態のコード
     * @return 該当件数
     */
    public long countByStatus(String code) {
        Status status = Status.of(code);
        return inquiryManagementService.countByStatus(status == null ? Status.NOT_STARTED : status);
    }
}
