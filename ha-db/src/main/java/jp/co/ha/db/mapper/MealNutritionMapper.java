package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.MealNutrition;

/**
 * 確定済みの栄養成分を管理する。
 *
 * @version 1.0.0
 */
public interface MealNutritionMapper {

    /**
     * 明細ごとに換算済みの全成分を保存する。
     *
     * @param rows
     *     登録する成分の一覧
     * @return 処理件数
     */
    int insert(@Param("rows") List<MealNutrition> rows);

    /**
     * 本人の食事の保存値を一括で取得する。
     *
     * @param userId
     *     認証済みの一般利用者ID
     * @param mealIds
     *     対象食事IDの一覧
     * @return 取得結果
     */
    List<MealNutrition> findValues(@Param("userId") long userId, @Param("mealIds") List<Long> mealIds);

    /**
     * 重量変更の対象明細だけ保存値を消去する。
     *
     * @param userId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @param detailId
     *     明細ID
     * @return 処理件数
     */
    int delete(@Param("userId") long userId, @Param("mealId") long mealId, @Param("detailId") long detailId);
}
