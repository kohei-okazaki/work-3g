package jp.co.ha.business.appuser.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.appuser.service.AdminAccountQueryService;
import jp.co.ha.business.db.crud.UserSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeUser;

/**
 * 管理者向け利用者一覧の検索の実装。
 *
 * @version 1.0.0
 */
@Service
public class AdminAccountQueryServiceImpl implements AdminAccountQueryService {

    /** 利用者検索 */
    private final UserSearchService search;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param search
     *     利用者検索
     */
    public AdminAccountQueryServiceImpl(UserSearchService search) {
        this.search = search;
    }

    @Override
    public List<CompositeUser> findAll(SelectOption option) {
        return search.findAll(option);
    }

    @Override
    public long count() {
        return search.countBySeqUserId(null);
    }
}
