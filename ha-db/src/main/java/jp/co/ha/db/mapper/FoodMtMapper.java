package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.FoodMt;

import org.apache.ibatis.annotations.Param;

/**
 * 食品の登録と公開済みの食品番号による照会を担う。
 *
 * @version 1.0.0
 */
public interface FoodMtMapper {

    /**
     * 未公開版の行を一括登録する。
     *
     * @param rows
     *     登録対象の空でない一覧
     * @return 登録件数
     */
    int insert(@Param("rows") List<FoodMt> rows);

    /**
     * 指定版に収録された食品を取得する。
     *
     * @param versionId
     *     成分表版ID
     * @param foodNo
     *     先頭ゼロを含む食品番号
     * @return 食品。公開実績がない場合や未収録の場合は null
     */
    FoodMt findReleased(@Param("versionId") Long versionId, @Param("foodNo") String foodNo);
}
