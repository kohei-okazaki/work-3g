package jp.co.ha.dashboard.user.service;

import java.util.Optional;

import org.springframework.ui.Model;

import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.user.form.UserSettingForm;

/**
 * 利用者設定フォームの初期表示と更新内容の変換。
 *
 * @version 1.0.0
 */
public interface UserSettingService {

    /**
     * 本人確認を行い、設定の確定に必要な情報を作成する。
     *
     * @param seqUserId
     *     認証本人のID
     * @param userSettingForm
     *     変更内容
     * @return 本人確認に成功した場合の更新情報
     */
    Optional<DashboardUserDto> prepare(Long seqUserId, UserSettingForm userSettingForm);

    /**
     * 設定フォームの入力値を更新する。
     *
     * @param seqUserId
     *     ユーザID
     * @param dto
     *     確認済みの設定情報
     * @return 退会した場合は true
     * @throws org.springframework.security.access.AccessDeniedException
     *     確認した本人と異なる場合
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean update(Long seqUserId, DashboardUserDto dto) throws BaseException;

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
