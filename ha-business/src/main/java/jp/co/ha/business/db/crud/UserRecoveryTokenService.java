package jp.co.ha.business.db.crud;

import java.util.Optional;

import jp.co.ha.db.entity.UserRecoveryToken;

/**
 * 利用者の回復トークンの登録と有効期限付き検索を定義する。
 *
 * @version 1.0.0
 */
public interface UserRecoveryTokenService {

    /**
     * ユーザ回復トークンを登録する
     *
     * @param entity
     *     ユーザ回復トークン
     */
    void create(UserRecoveryToken entity);

    /**
     * 以下の検索条件より、ユーザ回復トークンを検索する<br>
     * <ul>
     * <li>ユーザ回復トークン.ユーザID = 指定したユーザID</li>
     * <li>ユーザ回復トークン.旧方式のトークン = 指定したトークン</li>
     * <li>ユーザ回復トークン.トークン作成日時 > システム日時 - 1時間</li>
     * </ul>
     *
     * @param seqUserId
     *     ユーザID
     * @param token
     *     旧方式のトークン
     * @return ユーザ回復トークン
     */
    Optional<UserRecoveryToken> findBySeqUserIdAndTokenAndValidTokenCreateDate(
            Long seqUserId, String token);
}
