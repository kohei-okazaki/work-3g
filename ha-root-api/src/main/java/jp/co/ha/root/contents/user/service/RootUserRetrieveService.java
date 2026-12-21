package jp.co.ha.root.contents.user.service;

import jp.co.ha.root.contents.user.response.UserRetrieveApiResponse;

/**
 * 管理者の照会結果の変換。
 *
 * @version 1.0.0
 */
public interface RootUserRetrieveService {

    /**
     * 管理者と権限をレスポンスに設定する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param response
     *     設定先
     * @return 管理者が存在する場合は true
     */
    boolean populate(Long seqLoginId, UserRetrieveApiResponse response);
}
