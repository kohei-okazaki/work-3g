package jp.co.ha.db.mapper;

import jp.co.ha.db.entity.Workout;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import jp.co.ha.db.dto.WorkoutSummary;
import jp.co.ha.db.dto.WorkoutLine;

/**
 * Workout の所有者・実績単位の永続化を担当する。
 *
 * @version 1.0.0
 */
public interface WorkoutMapper {

    /**
     * 新規行を保存する。
     *
     * @param row
     *     保存する行
     * @return 登録件数
     */
    int insert(Workout row);

    /**
     * 本人の有効な実績を更新し、明細置換までロックする。
     *
     * @param row
     *     更新する行
     * @return 更新件数
     */
    int update(Workout row);

    /**
     * 本人の実績を論理削除する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     * @return 更新件数
     */
    int markDeleted(@Param("seqUserId") long seqUserId, @Param("id") long id);

    /**
     * 種目指定があればその種目を含む実績に絞る。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param exerciseId
     *     運動種目ID
     * @param offset
     *     先頭からの件数
     * @param limit
     *     取得上限
     * @return 指定範囲の実績見出し
     */
    List<WorkoutSummary> history(@Param("seqUserId") long seqUserId, @Param("exerciseId") Long exerciseId,
            @Param("offset") long offset, @Param("limit") int limit);

    /**
     * 実績IDまたは期間で本人の明細を取得する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param workoutId
     *     運動実績ID
     * @param from
     *     初日
     * @param to
     *     末日
     * @return 種目・セット順の明細
     */
    List<WorkoutLine> findLines(@Param("seqUserId") long seqUserId, @Param("workoutId") Long workoutId,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * 日付変更・削除に先立ち、本人の運動日を固定する。
     *
     * @param seqUserId
     *     本人のID
     * @param id
     *     運動ID
     * @return 変更前の運動日
     */
    LocalDate lockDate(@Param("seqUserId") long seqUserId, @Param("id") long id);
}
