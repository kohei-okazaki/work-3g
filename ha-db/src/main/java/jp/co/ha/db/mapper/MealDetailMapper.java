package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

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
     * @param userId
     *     認証済みの一般利用者ID
     * @param mealIds
     *     対象食事IDの一覧
     * @return 取得結果
     */
    List<MealItem> findItems(@Param("userId") long userId, @Param("mealIds") List<Long> mealIds);

    /**
     * 本人の明細の順序と重量を変更する。
     *
     * @param userId
     *     認証済みの一般利用者ID
     * @param detail
     *     明細
     * @return 処理件数
     */
    int update(@Param("userId") long userId, @Param("detail") MealDetail detail);

    /**
     * 本人が外した明細を保存成分とともに削除する。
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
