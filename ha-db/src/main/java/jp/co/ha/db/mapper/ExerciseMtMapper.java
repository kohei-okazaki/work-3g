package jp.co.ha.db.mapper;

import jp.co.ha.db.entity.ExerciseMt;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import jp.co.ha.db.dto.ExerciseDefinition;

/**
 * ExerciseMt の所有者・実績単位の永続化を担当する。
 *
 * @version 1.0.0
 */
public interface ExerciseMtMapper {

    /**
     * 新規行を保存する。
     *
     * @param row
     *     保存する行
     * @return 登録件数
     */
    int insert(ExerciseMt row);

    /**
     * 利用可能な標準種目と独自種目を取得する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @return 分類付き種目一覧
     */
    List<ExerciseDefinition> findAvailable(@Param("seqUserId") long seqUserId);
}
