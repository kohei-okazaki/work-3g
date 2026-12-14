package jp.co.ha.db.entity;

/**
 * 問い合わせステータスマスタの主キーを保持する。
 *
 * @version 1.0.0
 */
public class InquiryStatusMtKey {

    /** 問い合わせステータス。 */
    private String inquiryStatus;

    /**
     * 問い合わせステータスを返す。
     *
     * @return 問い合わせステータス
     */
    public String getInquiryStatus() {
        return inquiryStatus;
    }

    /**
     * 問い合わせステータスを設定する。
     *
     * @param inquiryStatus
     *     問い合わせステータス
     */
    public void setInquiryStatus(String inquiryStatus) {
        this.inquiryStatus = inquiryStatus;
    }
}
