package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * 健康情報の主キーを保持する。
 *
 * @version 1.0.0
 */
public class HealthInfoKey implements Serializable {

    /** 健康情報ID。 */
    private Long seqHealthInfoId;

    /**
     * 健康情報IDを返す。
     *
     * @return 健康情報ID
     */
    public Long getSeqHealthInfoId() {
        return seqHealthInfoId;
    }

    /**
     * 健康情報IDを設定する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     */
    public void setSeqHealthInfoId(Long seqHealthInfoId) {
        this.seqHealthInfoId = seqHealthInfoId;
    }
}
