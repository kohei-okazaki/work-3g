package jp.co.ha.root.contents.inquiry.service;

import jp.co.ha.root.contents.inquiry.request.InquiryEditApiRequest;

/**
 * 問い合わせ対応状況の更新リクエストの変換。
 *
 * @version 1.0.0
 */
public interface InquiryEditApiService {

    /**
     * 指定された問い合わせIDの問い合わせ情報を更新する
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @param request
     *     リクエスト情報
     * @return 更新した場合は true
     */
    boolean updateStatusById(Long seqInquiryMngId, InquiryEditApiRequest request);
}
