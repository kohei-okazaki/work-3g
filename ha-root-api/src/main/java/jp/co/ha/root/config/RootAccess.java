package jp.co.ha.root.config;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import jp.co.ha.business.user.type.RootRoleType;

/**
 * 自己編集での権限変更を認可する。
 *
 * @version 1.0.0
 */
@Component
public class RootAccess {

    /**
     * 管理者以外には登録済み権限を維持した編集だけを許可する。
     *
     * @param authentication
     *     現在の権限が設定された認証情報
     * @param requested
     *     編集後の権限
     * @return 既知かつ重複のない権限で、設定を許可する場合はtrue
     */
    public boolean canSetRoles(Authentication authentication, List<RootRoleType> requested) {
        if (requested == null || requested.isEmpty() || requested.stream().anyMatch(Objects::isNull)) {
            return false;
        }
        var current = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        var next = requested.stream().map(RootRoleType::getValue).collect(Collectors.toSet());
        return next.size() == requested.size()
                && (current.contains(RootRoleType.ADMIN.getValue()) || current.equals(next));
    }
}
