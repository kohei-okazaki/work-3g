package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.NutritionGoal;

/**
 * 本人の摂取目標を適用開始日ごとに管理する。
 *
 * @version 1.0.0
 */
public interface NutritionGoalMapper {

    /**
     * 期間初日に適用する直近の行と、その後の変更を日付順に取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param from
     *     期間の初日
     * @param to
     *     期間の最終日
     * @return 期間内で有効な履歴。初回登録前は空
     */
    List<NutritionGoal> findEffective(@Param("seqUserId") long seqUserId,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * 本人の同じ適用開始日だけを上書きする。
     *
     * @param goal
     *     当日からの設定
     */
    void save(NutritionGoal goal);
}
