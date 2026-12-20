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
     * @param id
     *     利用者 ID
     * @param hash
     *     照合済みのパスワードハッシュ
     * @return 有効なバージョン
     */
    Long findLoginVersion(long id, String hash);

    /**
     * 現在のセッションの有効性を確認する。
     *
     * @param id
     *     利用者 ID
     * @return 現在のバージョン
     */
    Long findCurrentVersion(long id);
}
