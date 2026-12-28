package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.DailyNutrientSum;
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
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealIds
     *     対象食事IDの一覧
     * @return 取得結果
     */
    List<MealNutrition> findValues(@Param("seqUserId") long seqUserId, @Param("mealIds") List<Long> mealIds);

    /**
     * 重量変更時に摂取量だけを一括更新する。
     *
     * @param seqUserId
     *     所有者
     * @param mealId
     *     食事ID
     * @param detailId
     *     明細ID
     * @param rows
     *     変更後の成分一覧
     * @return 更新件数
     */
    int updateAmounts(@Param("seqUserId") long seqUserId, @Param("mealId") long mealId,
            @Param("detailId") long detailId, @Param("rows") List<MealNutrition> rows);

    /**
     * 登録時の保存値だけを日付・成分・単位・状態ごとに集計する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param from
     *     期間の初日
     * @param to
     *     期間の最終日
     * @return 推定値と欠損を区別した未丸めの小計
     */
    List<DailyNutrientSum> sumByDateAndStatus(@Param("seqUserId") long seqUserId,
            @Param("from") LocalDate from, @Param("to") LocalDate to);
}
