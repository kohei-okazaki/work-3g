package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * よく利用する食品一覧取得に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class FavoriteFoodListApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 先頭を0とするページ番号 */
    @JsonProperty("page")
    private int page;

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
}
