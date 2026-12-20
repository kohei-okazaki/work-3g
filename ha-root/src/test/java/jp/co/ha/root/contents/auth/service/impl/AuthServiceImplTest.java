package jp.co.ha.root.contents.auth.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.RootLoginInfoSearchService;
import jp.co.ha.business.user.service.impl.AdministratorQueryServiceImpl;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.root.contents.auth.AuthInfo;

/**
 * 管理者ログイン情報の取得とアカウント状態への変換を検証する。
 *
 * @version 1.0.0
 */
public class AuthServiceImplTest {

    /**
     * 管理者サイトユーザログイン情報IDから検索した管理者情報で有効期限と削除状態を判定する。
     */
    @Test
    void loadsAccountStateFromStoredLogin() {
        RootLoginInfoSearchService searchService = mock(RootLoginInfoSearchService.class);
        RootLoginInfo login = new RootLoginInfo();
        login.setSeqRootLoginInfoId(42L);
        var encoder = new PasswordConfig().passwordEncoder();
        login.setPassword(encoder.encode("test-password"));
        login.setPasswordExpire(DateTimeUtil.getSysDate().toLocalDate().plusDays(1));
        login.setDeleteFlag(false);
        when(searchService.findById(42L)).thenReturn(Optional.of(login));

        AuthInfo account = service(searchService).loadUserByUsername("42");

        assertEquals("42", account.getUsername());
        assertTrue(encoder.matches("test-password", account.getPassword()));
        assertTrue(account.isEnabled());
        assertTrue(account.isAccountNonExpired());
        assertTrue(account.isAccountNonLocked());
        assertTrue(account.isCredentialsNonExpired());
        assertTrue(account.getAuthorities().isEmpty());

        account.setDeleteFlag(true);
        account.setPasswordExpire(DateTimeUtil.getSysDate().toLocalDate().minusDays(1));
        assertFalse(account.isEnabled());
        assertFalse(account.isAccountNonExpired());
    }

    /**
     * 空欄と半角数字以外の管理者サイトユーザログイン情報IDは検索前に拒否することを確認する。
     *
     * @param loginId
     *     不正な管理者サイトユーザログイン情報ID
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "admin", "-1", "４２" })
    void rejectsInvalidIdBeforeLookup(String loginId) {
        RootLoginInfoSearchService searchService = mock(RootLoginInfoSearchService.class);

        assertThrows(UsernameNotFoundException.class,
                () -> service(searchService).loadUserByUsername(loginId));
        verifyNoInteractions(searchService);
    }

    /**
     * 数字の管理者サイトユーザログイン情報IDに対応する情報がない場合に認証用の例外を返すことを確認する。
     */
    @Test
    void rejectsUnregisteredId() {
        RootLoginInfoSearchService searchService = mock(RootLoginInfoSearchService.class);
        when(searchService.findById(42L)).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> service(searchService).loadUserByUsername("42"));
    }

    /**
     * DB接続の代わりにログイン情報の検索モックを使う。
     *
     * @param searchService
     *     ログイン情報の検索モック
     * @return 検証対象の認証サービス
     */
    private AuthServiceImpl service(RootLoginInfoSearchService searchService) {
        AuthServiceImpl service = new AuthServiceImpl(new AdministratorQueryServiceImpl(searchService));
        return service;
    }
}
