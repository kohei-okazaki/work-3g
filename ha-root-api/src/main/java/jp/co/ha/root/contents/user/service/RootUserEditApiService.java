package jp.co.ha.root.contents.user.service;

import jp.co.ha.root.contents.user.request.UserEditApiRequest;

/**
 * 管理者の入力項目の変換。
 *
 * @version 1.0.0
 */
public interface RootUserEditApiService {

    /**
     * 入力内容を管理者の業務処理に渡す。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param request
     *     入力内容
     */
    void edit(Long seqLoginId, UserEditApiRequest request);
}
