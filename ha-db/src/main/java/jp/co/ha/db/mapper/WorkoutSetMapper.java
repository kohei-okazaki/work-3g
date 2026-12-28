package jp.co.ha.db.mapper;

import jp.co.ha.db.entity.WorkoutSet;

/**
 * WorkoutSet の所有者・実績単位の永続化を担当する。
 *
 * @version 1.0.0
 */
public interface WorkoutSetMapper {

    /**
     * 新規行を保存する。
     *
     * @param row
     *     保存する行
     * @return 登録件数
     */
    int insert(WorkoutSet row);

}
