package jp.co.ha.root.contents.user.service;

import jp.co.ha.root.contents.user.request.UserEntryApiRequest;

/**
 * 管理者の入力項目の変換。
 *
 * @version 1.0.0
 */
public interface AdministratorRegistrationApiService {

    /**
     * 入力内容を管理者の業務処理に渡す。
     *
     * @param request
     *     入力内容
     * @return 管理者 ID
     */
    Long entry(UserEntryApiRequest request);
}
