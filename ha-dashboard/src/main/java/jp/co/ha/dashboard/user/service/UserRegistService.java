package jp.co.ha.dashboard.user.service;

import java.util.Optional;

import jp.co.ha.business.user.dto.PendingDashboardUserRegistration;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.user.form.UserRegistForm;

/**
 * 利用者登録フォームの確認と登録内容の変換。
 *
 * @version 1.0.0
 */
public interface UserRegistService {

    /**
     * 入力内容を変換し、登録先の確認コードを発行する。
     *
     * @param form
     *     検証済みの入力
     * @param source
     *     接続元
     * @return コード送信に成功した申請。失敗時は空
     */
    Optional<PendingDashboardUserRegistration> prepare(UserRegistForm form, String source);

    /**
     * メール本人確認を経て登録を確定する。
     *
     * @param pending
     *     送信時に保持した申請
     * @param code
     *     入力された確認コード
     * @return 本人確認が成功した場合はtrue
     * @throws BaseException
     *     登録に失敗した場合
     */
    boolean register(PendingDashboardUserRegistration pending, String code) throws BaseException;
}
