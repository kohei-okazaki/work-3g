package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * 健康情報ファイル設定の主キーを保持する。
 *
 * @version 1.0.0
 */
public class HealthInfoFileSettingKey implements Serializable {

    /** ユーザID。 */
    private Long seqUserId;

    /**
     * ユーザIDを返す。
     *
     * @return ユーザID
     */
    public Long getSeqUserId() {
        return seqUserId;
    }

    /**
     * ユーザIDを設定する。
     *
     * @param seqUserId
     *     ユーザID
     */
    public void setSeqUserId(Long seqUserId) {
        this.seqUserId = seqUserId;
    }
}
