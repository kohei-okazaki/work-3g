package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.FoodCount;
import jp.co.ha.db.dto.FoodNutrient;
import jp.co.ha.db.entity.FoodNutritionMt;

/**
 * 食品別成分の登録、状態の分布検証と成分照会を担う。
 *
 * @version 1.0.0
 */
public interface FoodNutritionMtMapper {

    /**
     * 分析連携用に食品別成分を主キー順で取得する。
     *
     * @return 食品別成分一覧
     */
    List<FoodNutritionMt> findAll();

    /**
     * 行を一括登録する。
     *
     * @param rows
     *     登録対象の空でない一覧
     * @return 登録件数
     */
    int insert(@Param("rows") List<FoodNutritionMt> rows);

    /**
     * 数値化しない成分を含め、状態ごとに件数を集計する。
     *
     * @return 状態別の明細数
     */
    List<FoodCount> countByStatus();

    /**
     * 成分名・単位と基準値を表示順で取得する。
     *
     * @param foodNo
     *     先頭ゼロを含む食品番号
     * @return 当該食品の成分一覧
     */
    List<FoodNutrient> findByFoodNo(@Param("foodNo") String foodNo);

    /**
     * 検索結果の食品に限り、指定した成分を一括取得する。
     *
     * @param foodNos
     *     当該ページの食品番号
     * @param codes
     *     主成分コード
     * @return 食品番号、原表の表示順で並べた成分
     */
    List<FoodNutrient> findSummary(@Param("foodNos") List<String> foodNos, @Param("codes") List<String> codes);

    /**
     * 全件洗い替え専用。検証済み原本の登録と同じトランザクションで実行する。
     *
     * @return 削除件数
     */
    int deleteAll();
}
