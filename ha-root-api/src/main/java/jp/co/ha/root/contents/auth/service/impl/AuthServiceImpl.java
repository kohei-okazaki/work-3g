package jp.co.ha.root.contents.auth.service.impl;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.RootUserQueryService;
import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.root.contents.auth.AuthInfo;

/**
 * 認証サービス実装クラス<br>
 * SpringSecurityで使用する
 *
 * @version 1.0.0
 */
@Service("authService")
public class AuthServiceImpl implements UserDetailsService {

    /** 管理者サイトユーザログイン情報IDから管理者の認証情報を検索するサービス */
    private final RootUserQueryService rootUserQueryService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootUserQueryService
     *     管理者サイトユーザログイン情報IDから管理者の認証情報を検索するサービス
     */
    public AuthServiceImpl(RootUserQueryService rootUserQueryService) {
        this.rootUserQueryService = rootUserQueryService;
    }

    @Override
    public AuthInfo loadUserByUsername(String seqLoginId) throws UsernameNotFoundException {

        // 管理者サイトユーザログイン情報IDの妥当性チェック実施
        validate(seqLoginId);

        // 管理者サイトユーザログイン情報を検索
        RootLoginInfo rootLoginInfo = rootUserQueryService
                .findById(Long.valueOf(seqLoginId))
                .orElseThrow(() -> new UsernameNotFoundException("管理者の認証情報を確認できません"));

        AuthInfo authInfo = new AuthInfo();
        BeanUtil.copy(rootLoginInfo, authInfo);

        return authInfo;
    }

    /**
     * 指定した管理者サイトユーザログイン情報IDの妥当性チェックを行う
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @throws UsernameNotFoundException
     *     管理者サイトユーザログイン情報IDが不正の場合
     */
    private void validate(String seqLoginId) throws UsernameNotFoundException {

        if (StringUtil.isEmpty(seqLoginId) || !RegexType.HALF_NUMBER.is(seqLoginId)) {
            throw new UsernameNotFoundException("管理者の認証情報を確認できません");
        }
    }

}
