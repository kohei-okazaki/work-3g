package jp.co.ha.db.entity;

/**
 * 問い合わせ種別マスタの主キーを保持する。
 *
 * @version 1.0.0
 */
public class InquiryTypeMtKey {

    /** 問い合わせ種別。 */
    private String inquiryType;

    /**
     * 問い合わせ種別を返す。
     *
     * @return 問い合わせ種別
     */
    public String getInquiryType() {
        return inquiryType;
    }

    /**
     * 問い合わせ種別を設定する。
     *
     * @param inquiryType
     *     問い合わせ種別
     */
    public void setInquiryType(String inquiryType) {
        this.inquiryType = inquiryType;
    }
}
