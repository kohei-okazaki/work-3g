package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import jp.co.ha.business.user.type.RootRoleType;

/**
 * 管理者の自己編集における権限変更の境界を確認する。
 *
 * @version 1.0.0
 */
public class RootAccessTest {

    /**
     * 未知のコードが変換された null や重複を含む権限を管理者にも設定させない。
     */
    @Test
    void rejectsMissingUnknownAndDuplicateRoles() {
        var access = new RootAccess();
        var admin = UsernamePasswordAuthenticationToken.authenticated("42", null,
                List.of(new SimpleGrantedAuthority("00")));
        assertFalse(access.canSetRoles(admin, null));
        assertFalse(access.canSetRoles(admin, List.of()));
        assertFalse(access.canSetRoles(admin, Arrays.asList(RootRoleType.REF, null)));
        assertFalse(access.canSetRoles(admin, List.of(RootRoleType.REF, RootRoleType.REF)));
        assertTrue(access.canSetRoles(admin, List.of(RootRoleType.REF, RootRoleType.ENTRY)));
    }

    /**
     * 管理者以外は順序に依存せず、現在と同じ権限だけを指定できる。
     */
    @Test
    void keepsCurrentRolesForNonAdmin() {
        var access = new RootAccess();
        var editor = UsernamePasswordAuthenticationToken.authenticated("42", null,
                List.of(new SimpleGrantedAuthority("01"), new SimpleGrantedAuthority("02")));
        assertTrue(access.canSetRoles(editor, List.of(RootRoleType.ENTRY, RootRoleType.REF)));
        assertFalse(access.canSetRoles(editor, List.of(RootRoleType.REF)));
        assertFalse(access.canSetRoles(editor, List.of(RootRoleType.ADMIN)));
    }
}
