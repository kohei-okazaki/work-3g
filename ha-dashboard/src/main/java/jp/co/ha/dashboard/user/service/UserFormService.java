package jp.co.ha.dashboard.user.service;

import org.springframework.ui.Model;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.user.form.UserRegistForm;
import jp.co.ha.dashboard.user.form.UserSettingForm;

/**
 * 登録・設定フォームと利用者情報の変換。
 *
 * @version 1.0.0
 */
public interface UserFormService {

    /**
     * 登録済みか確認する。
     *
     * @param address
     *     メールアドレス
     * @return 登録済みの場合は true
     */
    boolean isExistByMailAddress(String address);

    /**
     * 登録フォームを利用者情報に変換する。
     *
     * @param regForm
     *     確認済みの登録フォーム
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void register(UserRegistForm regForm) throws BaseException;

    /**
     * 設定フォームの入力値を更新する。
     *
     * @param id
     *     利用者 ID
     * @param userSettingForm
     *     確認済みの設定フォーム
     * @return 退会した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean update(Long id, UserSettingForm userSettingForm) throws BaseException;

    /**
     * 設定画面の初期値を取得する。
     *
     * @param id
     *     利用者 ID
     * @param model
     *     有効期限の表示先
     * @return 初期フォーム
     */
    UserSettingForm load(Long id, Model model);
}
