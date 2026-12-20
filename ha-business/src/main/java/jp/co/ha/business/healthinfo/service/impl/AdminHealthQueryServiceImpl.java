package jp.co.ha.business.healthinfo.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.healthinfo.service.AdminHealthQueryService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeHealthInfo;

/**
 * 管理者向け健康情報一覧の検索の実装。
 *
 * @version 1.0.0
 */
@Service
public class AdminHealthQueryServiceImpl implements AdminHealthQueryService {

    /** 健康情報検索 */
    private final HealthInfoSearchService search;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param search
     *     健康情報検索
     */
    public AdminHealthQueryServiceImpl(HealthInfoSearchService search) {
        this.search = search;
    }

    @Override
    public List<CompositeHealthInfo> findHealthInfoDetailList(SelectOption option) {
        return search.findHealthInfoDetailList(option);
    }

    @Override
    public long count() {
        return search.countByHealthInfoIdAndSeqUserId(null, null);
    }
}
