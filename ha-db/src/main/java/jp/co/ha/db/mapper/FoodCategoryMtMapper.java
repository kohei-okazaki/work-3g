package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.dto.FoodCount;
import jp.co.ha.db.entity.FoodCategoryMt;

import org.apache.ibatis.annotations.Param;

/**
 * 食品分類の登録と群別の食品数の照合を担う。
 *
 * @version 1.0.0
 */
public interface FoodCategoryMtMapper {

    /**
     * 分析連携用に同じ版の分類を主キー順で取得する。
     *
     * @param versionId
     *     成分表版ID
     * @return 指定した版の分類一覧
     */
    List<FoodCategoryMt> findByVersion(@Param("versionId") Long versionId);

    /**
     * 未公開版の行を一括登録する。
     *
     * @param rows
     *     登録対象の空でない一覧
     * @return 登録件数
     */
    int insert(@Param("rows") List<FoodCategoryMt> rows);

    /**
     * 食品が一件もない分類も残して集計する。
     *
     * @param versionId
     *     成分表版ID
     * @return 群別の食品数
     */
    List<FoodCount> countFoods(@Param("versionId") Long versionId);
}
