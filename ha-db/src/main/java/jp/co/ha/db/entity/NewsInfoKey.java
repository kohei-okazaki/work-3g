package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * お知らせの主キーを保持する。
 *
 * @version 1.0.0
 */
public class NewsInfoKey implements Serializable {

    /** お知らせ情報ID。 */
    private Long seqNewsInfoId;

    /**
     * お知らせ情報IDを返す。
     *
     * @return お知らせ情報ID
     */
    public Long getSeqNewsInfoId() {
        return seqNewsInfoId;
    }

    /**
     * お知らせ情報IDを設定する。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     */
    public void setSeqNewsInfoId(Long seqNewsInfoId) {
        this.seqNewsInfoId = seqNewsInfoId;
    }
}
