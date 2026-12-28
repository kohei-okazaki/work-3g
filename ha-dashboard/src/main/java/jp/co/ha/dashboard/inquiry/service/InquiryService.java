package jp.co.ha.dashboard.inquiry.service;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.inquiry.service.InquiryWorkflowService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.inquiry.form.InquiryForm;
import jp.co.ha.db.entity.InquiryTypeMt;

/**
 * 問い合わせの入力内容と選択肢の変換。
 *
 * @version 1.0.0
 */
@Service
public class InquiryService {

    /** 問い合わせの照会 */
    private final InquiryManagementService inquiryManagementService;
    /** 問い合わせの受付と対応 */
    private final InquiryWorkflowService inquiryWorkflowService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiryManagementService
     *     問い合わせの照会
     * @param inquiryWorkflowService
     *     問い合わせの受付と対応
     */
    public InquiryService(InquiryManagementService inquiryManagementService,
            InquiryWorkflowService inquiryWorkflowService) {
        this.inquiryManagementService = inquiryManagementService;
        this.inquiryWorkflowService = inquiryWorkflowService;
    }

    /**
     * 選択肢を取得する。
     *
     * @return 問い合わせ種別
     */
    public List<InquiryTypeMt> getInquiryTypeMtList() {
        return inquiryManagementService.getInquiryTypeMtList();
    }

    /**
     * 確認用の種別名を取得する。
     *
     * @param form
     *     入力内容
     * @return 種別名
     */
    public String typeName(InquiryForm form) {
        return inquiryManagementService.getInquiryTypeMtList().stream()
                .filter(item -> form.getType().equals(item.getInquiryType()))
                .map(InquiryTypeMt::getName)
                .findFirst().orElse(form.getType());
    }

    /**
     * 問い合わせの入力を登録用に変換する。
     *
     * @param seqUserId
     *     ユーザID
     * @param form
     *     問い合わせ内容
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void register(Long seqUserId, InquiryForm form) throws BaseException {
        inquiryWorkflowService.submit(new InquiryDto(seqUserId, form.getTitle(), form.getType(), form.getBody()));
    }
}
