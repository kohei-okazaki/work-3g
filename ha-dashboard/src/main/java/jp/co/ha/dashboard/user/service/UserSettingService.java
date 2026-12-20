package jp.co.ha.dashboard.user.service;

import org.springframework.ui.Model;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.user.form.UserSettingForm;

/**
 * 利用者設定フォームの初期表示と更新内容の変換。
 *
 * @version 1.0.0
 */
public interface UserSettingService {

    /**
     * 設定フォームの入力値を更新する。
     *
     * @param seqUserId
     *     ユーザID
     * @param userSettingForm
     *     確認済みの設定フォーム
     * @return 退会した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean update(Long seqUserId, UserSettingForm userSettingForm) throws BaseException;

    /**
     * 設定画面の初期値を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param model
     *     有効期限の表示先
     * @return 初期フォーム
     */
    UserSettingForm load(Long seqUserId, Model model);
}
