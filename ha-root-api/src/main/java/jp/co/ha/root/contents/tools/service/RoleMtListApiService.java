package jp.co.ha.root.contents.tools.service;

import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse;

/**
 * 管理者権限の選択肢の変換。
 *
 * @version 1.0.0
 */
public interface RoleMtListApiService {

    /**
     * 選択肢をレスポンスに設定する。
     *
     * @param response
     *     設定先
     */
    void roles(RoleMtListApiResponse response);
}
