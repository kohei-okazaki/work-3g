package jp.co.ha.business.login.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;

/**
 * ログイン時と保護画面の要求時に利用者の認証世代を照合する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardLoginVersionService {

    /** 一般利用者の回復状態 */
    private final DashboardUserRecoverySearchService dashboardUserRecoverySearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserRecoverySearchService
     *     一般利用者の回復状態
     */
    public DashboardLoginVersionService(DashboardUserRecoverySearchService dashboardUserRecoverySearchService) {
        this.dashboardUserRecoverySearchService = dashboardUserRecoverySearchService;
    }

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
    public Long findLoginVersion(long seqUserId, String hash, String mailAddress) {
        return dashboardUserRecoverySearchService.findLoginVersion(seqUserId, hash, mailAddress);
    }

    /**
     * 現在のセッションの有効性を確認する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 現在のバージョン
     */
    public Long findCurrentVersion(long seqUserId) {
        return dashboardUserRecoverySearchService.findCurrentVersion(seqUserId);
    }
}
