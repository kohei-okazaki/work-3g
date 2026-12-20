package jp.co.ha.dashboard.inquiry.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.inquiry.service.InquiryWorkflowService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.inquiry.form.InquiryForm;
import jp.co.ha.dashboard.inquiry.service.InquiryFormService;
import jp.co.ha.db.entity.InquiryTypeMt;

/**
 * 問い合わせの入力内容と選択肢の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class InquiryFormServiceImpl implements InquiryFormService {

    /** 問い合わせの照会 */
    private final InquiryManagementService inquiryComponent;
    /** 問い合わせの受付と対応 */
    private final InquiryWorkflowService workflow;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiryComponent
     *     問い合わせの照会
     * @param workflow
     *     問い合わせの受付と対応
     */
    public InquiryFormServiceImpl(InquiryManagementService inquiryComponent,
            InquiryWorkflowService workflow) {
        this.inquiryComponent = inquiryComponent;
        this.workflow = workflow;
    }

    @Override
    public List<InquiryTypeMt> getInquiryTypeMtList() {
        return inquiryComponent.getInquiryTypeMtList();
    }

    @Override
    public String typeName(InquiryForm form) {
        return inquiryComponent.getInquiryTypeMtList().stream()
                .filter(item -> form.getType().equals(item.getInquiryType()))
                .map(InquiryTypeMt::getName)
                .findFirst().orElse(form.getType());
    }

    @Override
    public void register(Long id, InquiryForm form) throws BaseException {
        workflow.submit(new InquiryDto(id, form.getTitle(), form.getType(), form.getBody()));
    }
}
