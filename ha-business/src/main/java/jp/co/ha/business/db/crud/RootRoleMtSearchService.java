package jp.co.ha.business.db.crud;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.cache.RootRoleMtCacheComponent;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.mapper.RootRoleMtMapper;

/**
 * 管理者サイト権限マスタ検索サービス
 *
 * @version 1.0.0
 */
@Service
public class RootRoleMtSearchService {

    /** 管理者サイト権限マスタMapper */
    private final RootRoleMtMapper mapper;
    /** 管理者サイト権限マスタのキャッシュComponent */
    private final RootRoleMtCacheComponent rootRoleMtCacheComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイト権限マスタMapper
     * @param rootRoleMtCacheComponent
     *     管理者サイト権限マスタのキャッシュComponent
     */
    RootRoleMtSearchService(RootRoleMtMapper mapper,
            RootRoleMtCacheComponent rootRoleMtCacheComponent) {
        this.mapper = mapper;
        this.rootRoleMtCacheComponent = rootRoleMtCacheComponent;
    }

    /**
     * 指定した権限の管理者サイト権限マスタを検索する
     *
     * @param roles
     *     権限
     * @return 管理者サイト権限マスタリスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<RootRoleMt> findByRoles(List<String> roles) {
        return this.findAll().stream()
                .filter(e -> roles.contains(e.getRole()))
                .collect(Collectors.toList());
    }

    /**
     * 管理者サイト権限マスタを全件検索する
     *
     * @return 管理者サイト権限マスタリスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<RootRoleMt> findAll() {
        return rootRoleMtCacheComponent.get(mapper::findActive);
    }

}
