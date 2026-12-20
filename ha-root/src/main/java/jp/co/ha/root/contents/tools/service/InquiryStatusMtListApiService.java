package jp.co.ha.root.contents.tools.service;

import jp.co.ha.root.contents.tools.response.InquiryStatusMtListApiResponse;

/**
 * 問い合わせ状態の選択肢の変換。
 *
 * @version 1.0.0
 */
public interface InquiryStatusMtListApiService {

    /**
     * 選択肢をレスポンスに設定する。
     *
     * @param response
     *     設定先
     */
    void statuses(InquiryStatusMtListApiResponse response);
}
