package jp.co.ha.dashboard.user.service;

import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;

/**
 * 回復申請と再設定の画面から業務処理への橋渡し。
 *
 * @version 1.0.0
 */
public interface UserRecoveryService {

    /**
     * 回復申請を受け付ける。
     *
     * @param address
     *     申請先
     * @param source
     *     接続元
     */
    void requestMail(String address, String source);

    /**
     * 接続元の試行回数を確認してリンクを検証する。
     *
     * @param seqUserId
     *     ユーザID
     * @param token
     *     回復トークン
     * @param source
     *     接続元
     * @return 回復権限
     */
    RecoveryGrant openLink(long seqUserId, String token, String source);

    /**
     * 回復権限を再確認する。
     *
     * @param grant
     *     セッションに保持した回復権限
     */
    void checkGrant(RecoveryGrant grant);

    /**
     * パスワードを確認用に変換する。
     *
     * @param grant
     *     回復権限
     * @param password
     *     入力値
     * @return 確認済みパスワード
     */
    ConfirmedPassword preparePassword(RecoveryGrant grant, String password);

    /**
     * 確認済みのパスワードで再設定する。
     *
     * @param grant
     *     回復権限
     * @param hash
     *     確認済みのハッシュ
     */
    void resetPassword(RecoveryGrant grant, String hash);
}
