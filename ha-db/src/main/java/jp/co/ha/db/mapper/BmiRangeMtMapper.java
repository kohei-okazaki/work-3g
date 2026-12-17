package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.BmiRangeMtExample;

/**
 * BMI範囲マスタの検索を行う。
 *
 * @version 1.0.0
 */
public interface BmiRangeMtMapper {

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<BmiRangeMt> selectByExample(BmiRangeMtExample example);
}
