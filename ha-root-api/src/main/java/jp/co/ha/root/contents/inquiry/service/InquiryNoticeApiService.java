package jp.co.ha.root.contents.inquiry.service;

/**
 * 問い合わせ通知用の件数取得。
 *
 * @version 1.0.0
 */
public interface InquiryNoticeApiService {

    /**
     * 指定された問い合わせステータスの問い合わせ情報の件数を返す
     *
     * @param status
     *     問い合わせステータス
     * @return 件数
     */
    long countByStatus(String status);
}
