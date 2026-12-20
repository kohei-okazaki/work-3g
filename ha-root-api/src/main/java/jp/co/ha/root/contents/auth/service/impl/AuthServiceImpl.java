package jp.co.ha.root.contents.auth.service.impl;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.AdministratorQueryService;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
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

    /** 管理者サイトユーザログイン情報IDの検証結果を記録するロガー */
    private static final Logger LOG = LoggerFactory.getLogger(AuthServiceImpl.class);
    /** 管理者サイトユーザログイン情報IDから管理者の認証情報を検索するサービス */
    private final AdministratorQueryService administratorQueryService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param administratorQueryService
     *     管理者サイトユーザログイン情報IDから管理者の認証情報を検索するサービス
     */
    public AuthServiceImpl(AdministratorQueryService administratorQueryService) {
        this.administratorQueryService = administratorQueryService;
    }

    @Override
    public AuthInfo loadUserByUsername(String seqLoginId) throws UsernameNotFoundException {

        // 管理者サイトユーザログイン情報IDの妥当性チェック実施
        validate(seqLoginId);

        // 管理者サイトユーザログイン情報を検索
        RootLoginInfo rootLoginInfo = administratorQueryService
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

        if (StringUtil.isEmpty(seqLoginId)) {
            LOG.warn("ログインIDが未指定です. ログインID:" + seqLoginId);
            throw new UsernameNotFoundException("ログインIDが未指定です. ログインID:" + seqLoginId);
        } else if (!RegexType.HALF_NUMBER.is(seqLoginId)) {
            // 管理者サイトユーザログイン情報IDが半角数字でない場合
            LOG.warn("ログインIDが半角数字ではありません. ログインID:" + seqLoginId);
            throw new UsernameNotFoundException("ログインIDが半角数字ではありません. ログインID:" + seqLoginId);
        }

    }

}
