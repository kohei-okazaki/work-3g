package jp.co.ha.business.healthinfo.service;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeHealthInfo;

/**
 * 管理者向け健康情報一覧の検索。
 *
 * @version 1.0.0
 */
@Service
public class AdminHealthQueryService {

    /** 健康情報検索 */
    private final HealthInfoSearchService healthInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoSearchService
     *     健康情報検索
     */
    public AdminHealthQueryService(HealthInfoSearchService healthInfoSearchService) {
        this.healthInfoSearchService = healthInfoSearchService;
    }

    /**
     * BMI 区分を含む一覧を取得する。
     *
     * @param option
     *     並び順と取得範囲
     * @return 健康情報一覧
     */
    public List<CompositeHealthInfo> findHealthInfoDetailList(SelectOption option) {
        return healthInfoSearchService.findHealthInfoDetailList(option);
    }

    /**
     * 一覧の件数を求める。
     *
     * @return 対象件数
     */
    public long count() {
        return healthInfoSearchService.countByHealthInfoIdAndSeqUserId(null, null);
    }
}
