package jp.co.ha.business.user.service.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.RootLoginInfoSearchService;
import jp.co.ha.business.user.service.AdministratorQueryService;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;

/**
 * 管理者の認証と登録権限の照会の実装。
 *
 * @version 1.0.0
 */
@Service
public class AdministratorQueryServiceImpl implements AdministratorQueryService {

    /** 有効な管理者の検索 */
    private final RootLoginInfoSearchService search;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param search
     *     有効な管理者の検索
     */
    public AdministratorQueryServiceImpl(RootLoginInfoSearchService search) {
        this.search = search;
    }

    @Override
    public Optional<RootLoginInfo> findById(Long id) {
        return search.findById(id)
                .filter(account -> PasswordConfig.isSupportedHash(account.getPassword()));
    }

    @Override
    public List<CompositeRootUserInfo> findCompositeUserById(Long id) {
        return search.findCompositeUserById(id);
    }
}
