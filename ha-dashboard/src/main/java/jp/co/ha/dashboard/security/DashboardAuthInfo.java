package jp.co.ha.dashboard.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * 健康管理ダッシュボード認証情報
 *
 * @version 1.0.0
 */
public final class DashboardAuthInfo implements UserDetails {

    /** ダッシュボードの認証情報を直列化するときの互換性を識別する値 */
    private static final long serialVersionUID = 8612280150408665188L;

    /** 認証時に確定したユーザID */
    private final Long seqUserId;
    /** パスワードやメールアドレスの変更で進む認証世代 */
    private final Long recoveryVersion;
    /** 絶対期限の起点。切替前のセッションでは未設定 */
    private final Instant authenticatedAt;

    /**
     * 照合済みの本人と認証時点を固定する。
     *
     * @param seqUserId
     *     ユーザID
     * @param recoveryVersion
     *     DBで照合した認証世代
     * @param authenticatedAt
     *     認証時刻
     */
    public DashboardAuthInfo(long seqUserId, long recoveryVersion, Instant authenticatedAt) {
        this.seqUserId = seqUserId;
        this.recoveryVersion = recoveryVersion;
        this.authenticatedAt = authenticatedAt;
    }

    /**
     * 認証時刻を確認できない旧セッションと絶対期限に達したセッションを拒否する。
     *
     * @param now
     *     判定時刻
     * @param lifetime
     *     ログインからの有効期間
     * @return 期限内であればtrue
     */
    public boolean isWithinLifetime(Instant now, Duration lifetime) {
        return authenticatedAt != null && now.isBefore(authenticatedAt.plus(lifetime));
    }

    /**
     * 認証時に確認した世代を返す。
     *
     * @return DBと照合する認証世代
     */
    public Long getRecoveryVersion() {
        return recoveryVersion;
    }

    /**
     * 認証済みのユーザIDを返す。
     *
     * @return ユーザID
     */
    public Long getSeqUserId() {
        return seqUserId;
    }

    /**
     * 保護画面の操作対象をSpring Securityの認証情報から特定する。
     *
     * @param request
     *     認証済みのリクエスト
     * @return 本人のユーザID
     * @throws AccessDeniedException
     *     本人を特定できない場合
     */
    public static Long requireSeqUserId(HttpServletRequest request) {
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
        return seqUserId.toString();
    }
}
