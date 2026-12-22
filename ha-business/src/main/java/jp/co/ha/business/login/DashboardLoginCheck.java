package jp.co.ha.business.login;

import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_DELETE;
import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_EXIST;
import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_EXPIRED;
import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_INVALID_PASSWORD;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * ダッシュボード利用者のパスワードと一般利用者の有効性を確認する。
 *
 * @version 1.0.0
 */
public class DashboardLoginCheck {

    /** 登録時と同じ方式のパスワード照合処理 */
    private final PasswordEncoder passwordEncoder;

    /** 未登録時にも通常と同じ照合を行うための起動時生成値 */
    private final String DUMMY_HASH;

    /**
     * パスワードの照合に使用する共通設定を受け取る。
     *
     * @param passwordEncoder
     *     登録時と同じ方式のパスワード照合処理
     */
    public DashboardLoginCheck(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        this.DUMMY_HASH = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * ユーザ情報のチェックを行う<br>
     * <ul>
     * <li>検索したユーザ情報が存在しない場合</li>
     * <li>検索したユーザ情報のパスワードと入力したパスワードが一致しない場合</li>
     * <li>検索したユーザ情報が論理削除された場合</li>
     * <li>検索したユーザ情報が有効期限切れの場合</li>
     * </ul>
     *
     * @param user
     *     ユーザ情報
     * @param inputPassword
     *     入力されたパスワード
     * @return ログイン情報チェック結果
     */
    public DashboardLoginCheckResult check(Optional<DashboardUserInfo> user, String inputPassword) {

        DashboardLoginCheckResult result = new DashboardLoginCheckResult();
        String stored = user.map(DashboardUserInfo::getPassword).orElse(null);
        boolean supported = PasswordConfig.canMatch(inputPassword, stored);
        // bcryptのバイト上限超過など、実際の照合を省く組合せでも同じ経路を通す。
        boolean matches = passwordEncoder.matches(PasswordConfig.isValidInput(inputPassword)
                ? inputPassword : "invalid", supported ? stored : DUMMY_HASH);
        if (!supported || !matches) {
            result.addError();
            result.setErrorCode(user.isEmpty() ? DASHBOARD_USER_EXIST : DASHBOARD_USER_INVALID_PASSWORD);
            return result;
        }

        checkDeletionFlag(result, user.get());
        if (result.hasError()) {
            return result;
        }

        checkPasswordExpiry(result, user.get());
        if (result.hasError()) {
            return result;
        }

        return result;
    }

    /**
     * 削除済みの利用者にはログインを許可しない。
     *
     * @param result
     *     ログイン情報チェック結果
     * @param user
     *     ユーザ情報
     */
    private void checkDeletionFlag(DashboardLoginCheckResult result, DashboardUserInfo user) {
        if (user.getDeleteFlag()) {
            result.addError();
            result.setErrorCode(DASHBOARD_USER_DELETE);
        }
    }

    /**
     * パスワード有効期限がシステム日付より前の場合は、期限切れのエラーを設定する。
     *
     * @param result
     *     ログイン情報チェック結果
     * @param user
     *     ユーザ情報
     */
    private void checkPasswordExpiry(DashboardLoginCheckResult result, DashboardUserInfo user) {
        LocalDateTime sysdate = DateTimeUtil.getSysDate();
        if (DateTimeUtil.isBefore(user.getPasswordExpire(),
                DateTimeUtil.toLocalDate(sysdate), false)) {
            result.addError();
            result.setErrorCode(DASHBOARD_USER_EXPIRED);
        }
    }

}
