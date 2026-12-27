package jp.co.ha.db.mapper;

import jp.co.ha.db.entity.WorkoutExercise;
import org.apache.ibatis.annotations.Param;

/**
 * WorkoutExercise の所有者・実績単位の永続化を担当する。
 *
 * @version 1.0.0
 */
public interface WorkoutExerciseMapper {

    /**
     * 新規行を保存する。
     *
     * @param row
     *     保存する行
     * @return 登録件数
     */
    int insert(WorkoutExercise row);

    /**
     * 更新時に本人の有効な実績から旧明細を取り除く。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     * @return 削除件数
     */
    int deleteForUpdate(@Param("seqUserId") long seqUserId, @Param("id") long id);
}
