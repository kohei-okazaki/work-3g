package jp.co.ha.business.healthinfo.service;

import java.util.List;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeHealthInfo;

/**
 * 管理者向け健康情報一覧の検索。
 *
 * @version 1.0.0
 */
public interface AdminHealthQueryService {

    /**
     * BMI 区分を含む一覧を取得する。
     *
     * @param option
     *     並び順と取得範囲
     * @return 健康情報一覧
     */
    List<CompositeHealthInfo> findHealthInfoDetailList(SelectOption option);

    /**
     * 一覧の件数を求める。
     *
     * @return 対象件数
     */
    long count();
}
