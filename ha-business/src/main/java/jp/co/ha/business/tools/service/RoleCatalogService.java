package jp.co.ha.business.tools.service;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.RootRoleMtSearchService;
import jp.co.ha.db.entity.RootRoleMt;

/**
 * 管理者に割り当てられる権限の照会。
 *
 * @version 1.0.0
 */
@Service
public class RoleCatalogService {

    /** 管理者の登録・編集時に選択できる権限区分を取得するサービス */
    private final RootRoleMtSearchService rootRoleMtSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootRoleMtSearchService
     *     管理者の登録・編集時に選択できる権限区分を取得するサービス
     */
    public RoleCatalogService(RootRoleMtSearchService rootRoleMtSearchService) {
        this.rootRoleMtSearchService = rootRoleMtSearchService;
    }

    /**
     * 権限を取得する。
     *
     * @return 権限一覧
     */
    public List<RootRoleMt> findAll() {
        return rootRoleMtSearchService.findAll();
    }
}
