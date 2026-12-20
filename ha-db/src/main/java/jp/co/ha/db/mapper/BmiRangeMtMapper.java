package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.BmiRangeMt;

/**
 * BMI範囲マスタの検索を行う。
 *
 * @version 1.0.0
 */
public interface BmiRangeMtMapper {

    /**
     * 未削除のBMI範囲を取得する。
     *
     * @return 検索結果の一覧
     */
    List<BmiRangeMt> findActive();
}
