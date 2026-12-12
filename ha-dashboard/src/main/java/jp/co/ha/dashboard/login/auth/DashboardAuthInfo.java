package jp.co.ha.dashboard.login.auth;

import java.util.Collection;
import java.util.Collections;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.User;

/**
 * 健康管理ダッシュボード認証情報
 *
 * @version 1.0.0
 */
public class DashboardAuthInfo extends User implements UserDetails {

    /** ダッシュボードの認証情報を直列化するときの互換性を識別する値 */
    private static final long serialVersionUID = 8612280150408665188L;

    /** 認証時の回復バージョン。旧セッションの直列化データからの復元時はnull */
    private final Long RECOVERY_VERSION;

    /**
     * 登録済みの利用者情報をコピーし、ダッシュボードの認証に使う利用者情報を構築する。
     *
     * @param user
     *     認証情報に転記する登録済み利用者データ
     * @param recoveryVersion
     *     パスワード照合時点で有効な回復バージョン
     */
    public DashboardAuthInfo(User user, long recoveryVersion) {
        BeanUtil.copy(user, this);
        this.RECOVERY_VERSION = recoveryVersion;
    }

    /**
     * 認証時に確認した回復バージョンを返す。
     *
     * @return DBと照合する回復バージョン。切替前のセッションではnull
     */
    public Long getRecoveryVersion() {
        return RECOVERY_VERSION;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.emptyList();
    }

    @Override
    public String getUsername() {
        return getMailAddress();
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
        if (getPasswordExpire() == null) {
            return false;
        }
        return DateTimeUtil.isAfter(getPasswordExpire(),
                DateTimeUtil.toLocalDate(DateTimeUtil.getSysDate()), true);
    }

    @Override
    public boolean isEnabled() {
        return !Boolean.TRUE.equals(getDeleteFlag());
    }

}
