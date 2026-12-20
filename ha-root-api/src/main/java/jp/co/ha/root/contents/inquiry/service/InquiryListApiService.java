package jp.co.ha.root.contents.inquiry.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.root.contents.inquiry.response.InquiryListApiResponse;

/**
 * 問い合わせ一覧の取得条件と応答の変換。
 *
 * @version 1.0.0
 */
public interface InquiryListApiService {

    /**
     * 問い合わせ情報リストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 問い合わせ情報リスト
     * @throws BaseException
     *     S3からデータの取得に失敗した場合
     */
    List<InquiryListApiResponse.Inquiry> getInquiryList(Pageable pageable)
            throws BaseException;

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 問い合わせ一覧の総件数とページ情報
     */
    PagingView getPagingView(Pageable pageable);
}
