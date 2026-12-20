package jp.co.ha.root.contents.appuser.service;

import jp.co.ha.root.contents.appuser.request.AppUserEditApiRequest;

/**
 * 一般利用者の編集内容の変換。
 *
 * @version 1.0.0
 */
public interface AppUserEditApiService {

    /**
     * 入力項目にユーザIDを付けて更新する。
     *
     * @param seqUserId
     *     ユーザID
     * @param request
     *     編集項目
     * @return 更新対象が存在する場合は true
     */
    boolean edit(Long seqUserId, AppUserEditApiRequest request);
}
