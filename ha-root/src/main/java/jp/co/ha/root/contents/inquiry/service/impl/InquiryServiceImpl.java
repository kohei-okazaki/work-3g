package jp.co.ha.root.contents.inquiry.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.ASC;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.inquiry.service.InquiryWorkflowService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.root.contents.inquiry.request.InquiryEditApiRequest;
import jp.co.ha.root.contents.inquiry.response.InquiryListApiResponse;
import jp.co.ha.root.contents.inquiry.response.InquiryListApiResponse.Inquiry;
import jp.co.ha.root.contents.inquiry.service.InquiryService;

/**
 * 問い合わせサービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class InquiryServiceImpl implements InquiryService {

    /** 問い合わせの照会 */
    private final InquiryManagementService component;
    /** 問い合わせの受付と対応 */
    private final InquiryWorkflowService workflow;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param component
     *     問い合わせの照会
     * @param workflow
     *     問い合わせの受付と対応
     */
    public InquiryServiceImpl(InquiryManagementService component,
            InquiryWorkflowService workflow) {
        this.component = component;
        this.workflow = workflow;
    }

    @Override
    public List<Inquiry> getInquiryList(Pageable pageable) throws BaseException {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("REG_DATE", ASC)
                .pageable(pageable)
                .build();

        List<InquiryListApiResponse.Inquiry> list = new ArrayList<>();

        for (CompositeInquiry entity : component.getInquiryList(selectOption)) {
            InquiryListApiResponse.Inquiry inquiryResponse = new InquiryListApiResponse.Inquiry();

            // inquiryオブジェクト設定
            inquiryResponse.setSeqInquiryMngId(entity.seqInquiryMngId());
            inquiryResponse.setSeqUserId(entity.seqUserId());
            inquiryResponse.setSeqLoginId(entity.responderLoginId());
            inquiryResponse.setTitle(entity.title());
            inquiryResponse.setBody(component.getInquiryBody(entity));
            inquiryResponse.setRegDate(entity.regDate());
            inquiryResponse.setUpdateDate(entity.updateDate());

            // statusオブジェクト設定
            InquiryListApiResponse.Status status = new InquiryListApiResponse.Status();
            status.setLabel(entity.inquiryStatusName());
            status.setValue(entity.inquiryStatus());
            inquiryResponse.setStatus(status);

            // typeオブジェクト設定
            InquiryListApiResponse.Type type = new InquiryListApiResponse.Type();
            type.setLabel(entity.inquiryTypeName());
            type.setValue(entity.inquiryType());
            inquiryResponse.setType(type);

            list.add(inquiryResponse);
        }

        return list;
    }

    @Override
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "inquiry?page", component.count());
    }

    @Override
    public boolean updateStatusById(Long seqInquriyMngId, InquiryEditApiRequest request) {
        return workflow.respond(seqInquriyMngId, request.getStatus(), request.getSeqRootLoginInfoId());
    }

    @Override
    public long countByStatus(String status) {
        return workflow.countByStatus(status);
    }
}
