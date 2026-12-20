package jp.co.ha.dashboard.user.service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.user.form.UserRegistForm;

/**
 * 利用者登録フォームの確認と登録内容の変換。
 *
 * @version 1.0.0
 */
public interface UserRegistService {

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
}
