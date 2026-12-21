package jp.co.ha.business.login.service;

/**
 * パスワード・メールアドレスの変更や回復に伴う認証世代の照合。
 *
 * @version 1.0.0
 */
public interface DashboardLoginVersionService {

    /**
     * 照合済みのパスワードハッシュとメールアドレスが現在も一致する場合に認証世代を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param hash
     *     照合済みのパスワードハッシュ
     * @param mailAddress
     *     認証時のメールアドレス
     * @return 有効な認証世代。不一致または削除済みならnull
     */
    Long findLoginVersion(long seqUserId, String hash, String mailAddress);

    /**
     * 現在のセッションの有効性を確認する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 現在のバージョン
     */
    Long findCurrentVersion(long seqUserId);
}
