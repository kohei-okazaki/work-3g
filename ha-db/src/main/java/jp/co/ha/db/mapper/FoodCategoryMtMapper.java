package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.dto.FoodCount;
import jp.co.ha.db.entity.FoodCategoryMt;

/**
 * 食品分類の登録と群別の食品数の照合を担う。
 *
 * @version 1.0.0
 */
public interface FoodCategoryMtMapper {

    /**
     * 分析連携用に分類を主キー順で取得する。
     *
     * @return 分類一覧
     */
    List<FoodCategoryMt> findAll();

    /**
     * 行を一括登録する。
     *
     * @param source
     *     共通の出典
     * @param rows
     *     登録対象の空でない一覧
     * @return 登録件数
     */
    int insert(@Param("source") FoodCitation source, @Param("rows") List<FoodCategoryMt> rows);

    /**
     * 食品が一件もない分類も残して集計する。
     *
     * @return 群別の食品数
     */
    List<FoodCount> countFoods();

    /**
     * 全件洗い替え専用。検証済み原本の登録と同じトランザクションで実行する。
     *
     * @return 削除件数
     */
    int deleteAll();

    /**
     * 全分類に共通の出典を取得する。
     *
     * @return 原表の出典。未登録なら null
     */
    FoodCitation findSource();
}
