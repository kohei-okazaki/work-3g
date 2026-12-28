package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.DailyMealCount;
import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.dto.MealItem;
import jp.co.ha.db.entity.MealDetail;

/**
 * 食事に含まれる食品と重量を管理する。
 *
 * @version 1.0.0
 */
public interface MealDetailMapper {

    /**
     * 新規の明細を登録する。
     *
     * @param detail
     *     明細
     * @return 処理件数
     */
    int insert(MealDetail detail);

    /**
     * 本人の指定した食事の明細を入力順に取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealIds
     *     対象食事IDの一覧
     * @return 取得結果
     */
    List<MealItem> findItems(@Param("seqUserId") long seqUserId, @Param("mealIds") List<Long> mealIds);

    /**
     * 本人の明細の順序と重量を変更する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param detail
     *     明細
     * @return 処理件数
     */
    int update(@Param("seqUserId") long seqUserId, @Param("detail") MealDetail detail);

    /**
     * 本人が外した明細を保存成分とともに削除する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @param detailId
     *     明細ID
     * @return 処理件数
     */
    int delete(@Param("seqUserId") long seqUserId, @Param("mealId") long mealId, @Param("detailId") long detailId);

    /**
     * 期間の明細数を日付ごとに集計する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param from
     *     期間の初日
     * @param to
     *     期間の最終日
     * @return 記録日の明細数
     */
    List<DailyMealCount> countByDate(@Param("seqUserId") long seqUserId,
            @Param("from") LocalDate from, @Param("to") LocalDate to);
    /**
     * 対象期間に本人が保存した出典を重複なく取得する。
     *
     * @param seqUserId
     *     所有者
     * @param from
     *     開始日
     * @param to
     *     終了日
     * @return 保存時の出典一覧
     */
    List<FoodCitation> findSources(@Param("seqUserId") long seqUserId,
            @Param("from") LocalDate from, @Param("to") LocalDate to);
}
