package jp.co.ha.business.user.service;

import java.util.Optional;

import jp.co.ha.business.user.dto.PendingDashboardUserRegistration;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.common.exception.BaseException;

/**
 * メールによる登録先の確認と重複登録の防止を担当する。
 *
 * @version 1.0.0
 */
public interface DashboardUserRegistrationService {

    /**
     * 登録状態の照会前に確認コードを送る。
     *
     * @param user
     *     登録内容
     * @param password
     *     送信制限を通過した後にハッシュ化する入力
     * @param source
     *     接続元
     * @return 送信を受理した申請。制限・送信失敗時は空
     */
    Optional<PendingDashboardUserRegistration> issue(DashboardUserDto user, String password, String source);

    /**
     * 対象セッションから取り出して消費した申請を照合する。
     *
     * @param pending
     *     今回の申請
     * @param code
     *     確定画面からの入力
     * @return 登録先の確認ができた場合はtrue。既存の登録は変更しない
     * @throws BaseException
     *     登録に失敗した場合
     */
    boolean complete(PendingDashboardUserRegistration pending, String code) throws BaseException;
}
