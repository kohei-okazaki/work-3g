package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 食品検索に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class FoodSearchApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 食品名の検索条件。未指定の場合はnull */
    @JsonProperty("name")
    private String name;
    /** 食品分類コード。未指定の場合はnull */
    @JsonProperty("category_code")
    private String categoryCode;
    /** 先頭を0とするページ番号 */
    @JsonProperty("page")
    private int page;
    /** 参照する食品成分表の版ID。未指定の場合は現行版 */
    @JsonProperty("version_id")
    private Long versionId;

    /**
     * 食品名の検索条件を返す。
     *
     * @return 食品名の検索条件。未指定の場合はnull
     */
    public String getName() {
        return name;
    }

    /**
     * 食品名の検索条件を設定する。
     *
     * @param name
     *     食品名の検索条件。未指定の場合はnull
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 食品分類コードを返す。
     *
     * @return 食品分類コード。未指定の場合はnull
     */
    public String getCategoryCode() {
        return categoryCode;
    }

    /**
     * 食品分類コードを設定する。
     *
     * @param categoryCode
     *     食品分類コード。未指定の場合はnull
     */
    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    /**
     * 先頭を0とするページ番号を返す。
     *
     * @return 先頭を0とするページ番号
     */
    public int getPage() {
        return page;
    }

    /**
     * 先頭を0とするページ番号を設定する。
     *
     * @param page
     *     先頭を0とするページ番号
     */
    public void setPage(int page) {
        this.page = page;
    }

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
