package jp.co.ha.root.contents.tools.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.ASC;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jp.co.ha.business.tools.service.InquiryStatusMtSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.root.contents.tools.response.InquiryStatusMtListApiResponse;
import jp.co.ha.root.contents.tools.service.InquiryStatusMtListApiService;

/**
 * 問い合わせ状態の選択肢の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class InquiryStatusMtListApiServiceImpl implements InquiryStatusMtListApiService {

    /** 問い合わせ状態の表示順 */
    private static final SelectOption SELECT_OPTION = new SelectOptionBuilder()
            .orderBy("INQUIRY_STATUS", ASC).build();

    /** 問い合わせ状態の検索 */
    private final InquiryStatusMtSearchService inquiryStatusMtSearchService;

    /**
     * 問い合わせ状態の検索を行う業務サービスを受け取る。
     *
     * @param inquiryStatusMtSearchService
     *     問い合わせ状態の検索
     */
    public InquiryStatusMtListApiServiceImpl(InquiryStatusMtSearchService inquiryStatusMtSearchService) {
        this.inquiryStatusMtSearchService = inquiryStatusMtSearchService;
    }

    @Override
    public void statuses(InquiryStatusMtListApiResponse response) {
        List<InquiryStatusMt> list = inquiryStatusMtSearchService.findAll(SELECT_OPTION);

        response.setStatuses(list.stream().map(e -> {
            InquiryStatusMtListApiResponse.Status status = new InquiryStatusMtListApiResponse.Status();
            status.setLabel(e.getName());
            status.setValue(e.getInquiryStatus());
            return status;
        }).collect(Collectors.toList()));
    }
}
