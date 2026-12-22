package jp.co.ha.dashboard.user.service;

import org.springframework.ui.Model;

import jp.co.ha.dashboard.security.DashboardAuthInfo;

/**
 * 本人の外部キー操作を業務処理に渡す。
 *
 * @version 1.0.0
 */
public interface DashboardUserApiKeyService {

    /**
     * 発行・失効結果を今回の応答に設定する。
     *
     * @param principal
     *     ログイン本人
     * @param currentPassword
     *     本人確認用の入力
     * @param operation
     *     選択した操作
     * @param model
     *     操作結果の表示先
     */
    void update(DashboardAuthInfo principal, String currentPassword, String operation, Model model);
}
