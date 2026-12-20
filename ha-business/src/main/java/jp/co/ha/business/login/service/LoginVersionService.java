package jp.co.ha.business.login.service;

/**
 * パスワード再設定後のセッション検証。
 *
 * @version 1.0.0
 */
public interface LoginVersionService {

    /**
     * ログイン時の有効な回復バージョンを取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param hash
     *     照合済みのパスワードハッシュ
     * @return 有効なバージョン
     */
    Long findLoginVersion(long seqUserId, String hash);

    /**
     * 現在のセッションの有効性を確認する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 現在のバージョン
     */
    Long findCurrentVersion(long seqUserId);
}
