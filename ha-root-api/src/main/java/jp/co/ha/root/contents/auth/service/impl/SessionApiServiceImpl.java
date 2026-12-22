package jp.co.ha.root.contents.auth.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.RootUserQueryService;
import jp.co.ha.business.user.type.RootRoleType;
import jp.co.ha.root.contents.auth.RootSession;
import jp.co.ha.root.contents.auth.response.SessionApiResponse;
import jp.co.ha.root.contents.auth.response.SessionApiResponse.Role;
import jp.co.ha.root.contents.auth.service.SessionApiService;

/**
 * セッションの期限と管理者の現在の状態を照合し、照合済みの権限を画面にも返す。
 *
 * @version 1.0.0
 */
@Service
public class SessionApiServiceImpl implements SessionApiService {

    /** 管理者と割り当て権限の取得元 */
    private final RootUserQueryService rootUserQueryService;

    /**
     * 権限を含む管理者検索を受け取る。
     *
     * @param rootUserQueryService
     *     管理者の検索サービス
     */
    public SessionApiServiceImpl(RootUserQueryService rootUserQueryService) {
        this.rootUserQueryService = rootUserQueryService;
    }

    @Override
    public List<Role> currentRoles(RootSession session) {
        if (!session.expiresAt().isAfter(Instant.now())) {
            return List.of();
        }
        var rows = rootUserQueryService.findWithRolesById(session.loginId());
        if (rows.isEmpty()) {
            return List.of();
        }
        var rootLoginWithRoles = rows.getFirst();
        if (rootLoginWithRoles.deleteFlag() || rootLoginWithRoles.passwordExpire().isBefore(LocalDate.now())
                || !session.matchesVersion(rootLoginWithRoles.password())) {
            return List.of();
        }
        return rows.stream().filter(row -> RootRoleType.of(row.role()) != null)
                .map(row -> new Role(row.role(), row.roleName())).toList();
    }

    @Override
    public SessionApiResponse describe(Authentication authentication, String token) {
        if (authentication == null) {
            return new SessionApiResponse(null, List.of(), token);
        }
        var roles = authentication.getAuthorities().stream().filter(Role.class::isInstance)
                .map(Role.class::cast).toList();
        return new SessionApiResponse(authentication.getName(), roles, token);
    }
}
