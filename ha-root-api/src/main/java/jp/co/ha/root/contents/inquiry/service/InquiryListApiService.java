package jp.co.ha.root.contents.inquiry.service;

import static jp.co.ha.common.db.SelectOption.SortType.ASC;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.root.contents.inquiry.response.InquiryListApiResponse;
import jp.co.ha.root.contents.inquiry.response.InquiryListApiResponse.Inquiry;

/**
 * 問い合わせ一覧の取得条件と応答の変換。
 *
 * @version 1.0.0
 */
@Service
public class InquiryListApiService {

    /** 問い合わせの検索 */
    private final InquiryManagementService inquiryManagementService;

    /**
     * 問い合わせの検索を行う業務サービスを受け取る。
     *
     * @param inquiryManagementService
     *     問い合わせの検索
     */
    public InquiryListApiService(InquiryManagementService inquiryManagementService) {
        this.inquiryManagementService = inquiryManagementService;
    }

    /**
     * 問い合わせ情報リストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 問い合わせ情報リスト
     * @throws BaseException
     *     S3からデータの取得に失敗した場合
     */
    public List<Inquiry> getInquiryList(Pageable pageable) throws BaseException {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("REG_DATE", ASC)
                .pageable(pageable)
                .build();

        List<InquiryListApiResponse.Inquiry> list = new ArrayList<>();

        for (CompositeInquiry entity : inquiryManagementService.getInquiryList(selectOption)) {
            InquiryListApiResponse.Inquiry inquiryResponse = new InquiryListApiResponse.Inquiry();

            // inquiryオブジェクト設定
            inquiryResponse.setSeqInquiryMngId(entity.seqInquiryMngId());
            inquiryResponse.setSeqUserId(entity.seqUserId());
            inquiryResponse.setSeqLoginId(entity.responderLoginId());
            inquiryResponse.setTitle(entity.title());
            inquiryResponse.setBody(inquiryManagementService.getInquiryBody(entity));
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

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 問い合わせ一覧の総件数とページ情報
     */
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "inquiry?page", inquiryManagementService.count());
    }
}
