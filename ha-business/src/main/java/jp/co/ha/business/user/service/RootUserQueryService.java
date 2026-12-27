package jp.co.ha.business.user.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.RootLoginInfoSearchService;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;

/**
 * 管理サイトのユーザの認証に使えるログイン情報と付与済みの権限を照会する。
 *
 * @version 1.0.0
 */
@Service
public class RootUserQueryService {

    /** 有効な管理者の検索 */
    private final RootLoginInfoSearchService rootLoginInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootLoginInfoSearchService
     *     有効な管理者の検索
     */
    public RootUserQueryService(RootLoginInfoSearchService rootLoginInfoSearchService) {
        this.rootLoginInfoSearchService = rootLoginInfoSearchService;
    }

    /**
     * 認証可能な管理者を取得する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 認証対象
     */
    public Optional<RootLoginInfo> findById(Long seqLoginId) {
        return rootLoginInfoSearchService.findById(seqLoginId)
                .filter(rootLoginInfo -> PasswordConfig.isSupportedHash(rootLoginInfo.getPassword()));
    }

    /**
     * 権限を含む管理者情報を取得する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 権限別の管理者情報
     */
    public List<CompositeRootUserInfo> findWithRolesById(Long seqLoginId) {
        return rootLoginInfoSearchService.findWithRolesById(seqLoginId);
    }
}
