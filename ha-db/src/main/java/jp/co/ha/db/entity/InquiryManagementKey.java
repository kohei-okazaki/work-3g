package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * 問い合わせの主キーを保持する。
 *
 * @version 1.0.0
 */
public class InquiryManagementKey implements Serializable {

    /** 問い合わせID。 */
    private Long seqInquiryMngId;

    /**
     * 問い合わせIDを返す。
     *
     * @return 問い合わせID
     */
    public Long getSeqInquiryMngId() {
        return seqInquiryMngId;
    }

    /**
     * 問い合わせIDを設定する。
     *
     * @param seqInquiryMngId
     *     問い合わせID
     */
    public void setSeqInquiryMngId(Long seqInquiryMngId) {
        this.seqInquiryMngId = seqInquiryMngId;
    }
}
