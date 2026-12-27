package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 栄養素一覧取得に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class NutrientListApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 参照する食品成分表の版ID。未指定の場合は現行版 */
    @JsonProperty("version_id")
    private Long versionId;

    /**
     * 参照する食品成分表の版IDを返す。
     *
     * @return 参照する食品成分表の版ID。未指定の場合は現行版
     */
    public Long getVersionId() {
        return versionId;
    }

    /**
     * 参照する食品成分表の版IDを設定する。
     *
     * @param versionId
     *     参照する食品成分表の版ID。未指定の場合は現行版
     */
    public void setVersionId(Long versionId) {
        this.versionId = versionId;
    }
}
