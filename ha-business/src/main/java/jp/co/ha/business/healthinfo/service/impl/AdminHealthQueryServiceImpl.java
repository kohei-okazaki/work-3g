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
    private final HealthInfoSearchService healthInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoSearchService
     *     健康情報検索
     */
    public AdminHealthQueryServiceImpl(HealthInfoSearchService healthInfoSearchService) {
        this.healthInfoSearchService = healthInfoSearchService;
    }

    @Override
    public List<CompositeHealthInfo> findHealthInfoDetailList(SelectOption option) {
        return healthInfoSearchService.findHealthInfoDetailList(option);
    }

    @Override
    public long count() {
        return healthInfoSearchService.countByHealthInfoIdAndSeqUserId(null, null);
    }
}
