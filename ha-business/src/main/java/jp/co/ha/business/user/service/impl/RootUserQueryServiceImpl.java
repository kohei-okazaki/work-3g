package jp.co.ha.business.user.service.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.RootLoginInfoSearchService;
import jp.co.ha.business.user.service.RootUserQueryService;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;

/**
 * 管理サイトのユーザの認証に使えるログイン情報と付与済みの権限を照会する。
 *
 * @version 1.0.0
 */
@Service
public class RootUserQueryServiceImpl implements RootUserQueryService {

    /** 有効な管理者の検索 */
    private final RootLoginInfoSearchService rootLoginInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootLoginInfoSearchService
     *     有効な管理者の検索
     */
    public RootUserQueryServiceImpl(RootLoginInfoSearchService rootLoginInfoSearchService) {
        this.rootLoginInfoSearchService = rootLoginInfoSearchService;
    }

    @Override
    public Optional<RootLoginInfo> findById(Long seqLoginId) {
        return rootLoginInfoSearchService.findById(seqLoginId)
                .filter(rootLoginInfo -> PasswordConfig.isSupportedHash(rootLoginInfo.getPassword()));
    }

    @Override
    public List<CompositeRootUserInfo> findWithRolesById(Long seqLoginId) {
        return rootLoginInfoSearchService.findWithRolesById(seqLoginId);
    }
}
