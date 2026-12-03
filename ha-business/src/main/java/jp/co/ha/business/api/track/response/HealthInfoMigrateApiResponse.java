package jp.co.ha.business.api.track.response;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * 健康情報連携APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class HealthInfoMigrateApiResponse extends BaseTrackApiResponse
        implements BaseApiResponse {

    /** 連携先が応答に含める健康情報の識別子 */
    @JsonProperty("id")
    private Long id;

    /** 連携日時 */
    @JsonProperty("synced_at")
    @JsonFormat(pattern = "yyyy/MM/dd HH:mm:ss", timezone = "Asia/Tokyo")
    private LocalDateTime syncedAt;

    /**
     * IDを返す
     * 
     * @return 連携API応答の {@code id} 項目。応答で省略された場合は {@code null}
     */
    public Long getId() {
        return id;
    }

    /**
     * IDを設定する
     * 
     * @param id
     *     連携API応答の識別子
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 連携日時を返す
     * 
     * @return 連携先が処理を完了した日時
     */
    public LocalDateTime getSyncedAt() {
        return syncedAt;
    }

    /**
     * 連携日時を設定する
     * 
     * @param syncedAt
     *     連携日時
     */
    public void setSyncedAt(LocalDateTime syncedAt) {
        this.syncedAt = syncedAt;
    }

}
