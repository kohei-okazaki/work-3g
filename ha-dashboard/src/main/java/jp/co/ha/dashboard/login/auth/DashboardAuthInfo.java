package jp.co.ha.dashboard.login.auth;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.User;

/**
 * 健康管理ダッシュボード認証情報
 *
 * @version 1.0.0
 */
public class DashboardAuthInfo implements UserDetails {

    /** ダッシュボードの認証情報を直列化するときの互換性を識別する値 */
    private static final long serialVersionUID = 8612280150408665188L;

    /** 認証時に確定した操作対象 */
    private final Long seqUserId;
    /** ログイン名 */
    private final String username;
    /** 認証情報の有効期限 */
    private final LocalDate passwordExpire;
    /** ログイン時のアカウント有効状態 */
    private final boolean enabled;
    /** 認証時の回復バージョン。旧セッションの直列化データからの復元時はnull */
    private final Long recoveryVersion;

    /**
     * パスワードやAPIキーを保持せず、認証に必要な情報を固定する。
     *
     * @param user
     *     認証情報に転記する登録済み利用者データ
     * @param recoveryVersion
     *     パスワード照合時点で有効な回復バージョン
     */
    public DashboardAuthInfo(User user, long recoveryVersion) {
        this(user.getSeqUserId(), user.getMailAddress(), user.getPasswordExpire(),
                !Boolean.TRUE.equals(user.getDeleteFlag()), recoveryVersion);
    }

    /**
     * 認証後のセッションに保持する属性を確定する。
     *
     * @param seqUserId
     *     認証本人のID
     * @param username
     *     ログイン名
     * @param passwordExpire
     *     パスワードの有効期限
     * @param enabled
     *     アカウントが有効な場合はtrue
     * @param recoveryVersion
     *     ログイン時の回復バージョン
     */
    private DashboardAuthInfo(Long seqUserId, String username, LocalDate passwordExpire,
            boolean enabled, long recoveryVersion) {
        this.seqUserId = seqUserId;
        this.username = username;
        this.passwordExpire = passwordExpire;
        this.enabled = enabled;
        this.recoveryVersion = recoveryVersion;
    }

    /**
     * 認証時に確認した回復バージョンを返す。
     *
     * @return DBと照合する回復バージョン。切替前のセッションではnull
     */
    public Long getRecoveryVersion() {
        return recoveryVersion;
    }

    /**
     * 認証済みの利用者IDを返す。
     *
     * @return 利用者ID
     */
    public Long getSeqUserId() {
        return seqUserId;
    }

    /**
     * 保護画面の操作対象をSpring Securityの認証情報から特定する。
     *
     * @param request
     *     認証済みのリクエスト
     * @return 本人の利用者ID
     * @throws AccessDeniedException
     *     本人を特定できない場合
     */
    public static Long requireUserId(HttpServletRequest request) {
        if (request.getUserPrincipal() instanceof Authentication authentication
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof DashboardAuthInfo principal
                && principal.getSeqUserId() != null) {
            return principal.getSeqUserId();
        }
        throw new AccessDeniedException("認証情報を確認できません");
    }

    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.emptyList();
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        if (passwordExpire == null) {
            return false;
        }
        return DateTimeUtil.isAfter(passwordExpire,
                DateTimeUtil.toLocalDate(DateTimeUtil.getSysDate()), true);
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

}
