package jp.co.ha.dashboard.inquiry.service;

import java.util.List;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.inquiry.form.InquiryForm;
import jp.co.ha.db.entity.InquiryTypeMt;

/**
 * 問い合わせの入力内容と選択肢の変換。
 *
 * @version 1.0.0
 */
public interface InquiryService {

    /**
     * 選択肢を取得する。
     *
     * @return 問い合わせ種別
     */
    List<InquiryTypeMt> getInquiryTypeMtList();

    /**
     * 確認用の種別名を取得する。
     *
     * @param form
     *     入力内容
     * @return 種別名
     */
    String typeName(InquiryForm form);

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
    void register(Long seqUserId, InquiryForm form) throws BaseException;
}
