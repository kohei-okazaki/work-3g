package jp.co.ha.business.login;

import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_DELETE;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_EXIST;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_EXPIRED;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_INVALID_PASSWORD;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * ログイン情報チェッククラス
 *
 * @version 1.0.0
 */
public class LoginCheck {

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
    public LoginCheck(PasswordEncoder passwordEncoder) {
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
    public LoginCheckResult check(Optional<DashboardUserInfo> user, String inputPassword) {

        LoginCheckResult result = new LoginCheckResult();
        String stored = user.map(DashboardUserInfo::getPassword).orElse(null);
        boolean supported = PasswordConfig.canMatch(inputPassword, stored);
        // bcryptのバイト上限超過など、実際の照合を省く組合せでも同じ経路を通す。
        boolean matches = passwordEncoder.matches(PasswordConfig.isValidInput(inputPassword)
                ? inputPassword : "invalid", supported ? stored : DUMMY_HASH);
        if (!supported || !matches) {
            result.addError();
            result.setErrorCode(user.isEmpty() ? ACCOUNT_EXIST : ACCOUNT_INVALID_PASSWORD);
            return result;
        }

        checkDeleteUser(result, user.get());
        if (result.hasError()) {
            return result;
        }

        checkUserExpired(result, user.get());
        if (result.hasError()) {
            return result;
        }

        return result;
    }

    /**
     * ユーザ情報が有効かどうかチェック<br>
     * 有効でない場合、エラー
     *
     * @param result
     *     ログイン情報チェック結果
     * @param user
     *     ユーザ情報
     */
    private void checkDeleteUser(LoginCheckResult result, DashboardUserInfo user) {
        if (user.getDeleteFlag()) {
            result.addError();
            result.setErrorCode(ACCOUNT_DELETE);
        }
    }

    /**
     * ユーザのパスワード有効期限を検証する。
     * パスワード有効期限がシステム日付より前の場合は、ログイン検証結果に期限切れのエラーを設定する。
     *
     * @param result
     *     ログイン情報チェック結果
     * @param user
     *     ユーザ情報
     */
    private void checkUserExpired(LoginCheckResult result, DashboardUserInfo user) {
        LocalDateTime sysdate = DateTimeUtil.getSysDate();
        if (DateTimeUtil.isBefore(user.getPasswordExpire(),
                DateTimeUtil.toLocalDate(sysdate), false)) {
            result.addError();
            result.setErrorCode(ACCOUNT_EXPIRED);
        }
    }

}
