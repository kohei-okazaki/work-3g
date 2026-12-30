package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.AnalysisMeal;
import jp.co.ha.db.entity.Meal;

/**
 * 本人の食事と更新世代を管理する。
 *
 * @version 1.0.0
 */
public interface MealMapper {

    /**
     * 食数と入力識別に必要な本人の食事だけを取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param from
     *     開始日
     * @param to
     *     終了日（含む）
     * @return 食事日、食事ID順の未削除の食事
     */
    List<AnalysisMeal> findAnalysisMeals(@Param("seqUserId") long seqUserId, @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /**
     * 食事を登録し、採番を受け取る。
     *
     * @param meal
     *     食事
     * @return 処理件数
     */
    int insert(Meal meal);

    /**
     * 本人の未削除の食事を取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @return 食事。対象外はnull
     */
    Meal find(@Param("seqUserId") long seqUserId, @Param("mealId") long mealId);

    /**
     * 期間内の食事を親単位で取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param from
     *     開始日
     * @param to
     *     終了日
     * @param mealType
     *     食事区分
     * @param offset
     *     先頭からの件数
     * @param limit
     *     取得上限
     * @return 取得結果
     */
    List<Meal> history(@Param("seqUserId") long seqUserId, @Param("from") LocalDate from, @Param("to") LocalDate to,
            @Param("mealType") String mealType, @Param("offset") long offset, @Param("limit") int limit);

    /**
     * 同一世代の食事を更新する。
     *
     * @param meal
     *     食事
     * @return 処理件数
     */
    int update(Meal meal);

    /**
     * 同一世代の食事を論理削除する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @param revision
     *     更新世代
     * @return 処理件数
     */
    int delete(@Param("seqUserId") long seqUserId, @Param("mealId") long mealId, @Param("revision") long revision);
}
