package jp.co.ha.dashboard.login.service;

import org.springframework.ui.Model;

/**
 * ログイン後の健康情報とグラフの表示。
 *
 * @version 1.0.0
 */
public interface LoginService {

    /**
     * 登録状況を TOP 画面に設定する。
     *
     * @param seqUserId
     *     ユーザID
     * @param model
     *     表示先
     * @param preset
     *     分析期間の選択
     * @param from
     *     開始日
     * @param to
     *     終了日
     */
    void populate(Long seqUserId, Model model, String preset, String from, String to);
}
