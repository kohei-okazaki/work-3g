package jp.co.ha.dashboard.login.service;

import org.springframework.ui.Model;

/**
 * ログイン後の健康情報とグラフの表示。
 *
 * @version 1.0.0
 */
public interface LoginViewService {

    /**
     * 登録状況を TOP 画面に設定する。
     *
     * @param id
     *     利用者 ID
     * @param model
     *     表示先
     */
    void populate(Long id, Model model);
}
