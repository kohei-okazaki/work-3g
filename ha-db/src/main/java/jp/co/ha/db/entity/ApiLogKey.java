package jp.co.ha.db.entity;

/**
 * API通信ログの主キーを保持する。
 *
 * @version 1.0.0
 */
public class ApiLogKey {

    /** API通信ログID。 */
    private Long seqApiLogId;

    /**
     * API通信ログIDを返す。
     *
     * @return API通信ログID
     */
    public Long getSeqApiLogId() {
        return seqApiLogId;
    }

    /**
     * API通信ログIDを設定する。
     *
     * @param seqApiLogId
     *     API通信ログID
     */
    public void setSeqApiLogId(Long seqApiLogId) {
        this.seqApiLogId = seqApiLogId;
    }
}
