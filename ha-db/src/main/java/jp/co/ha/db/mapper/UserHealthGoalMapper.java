package jp.co.ha.db.mapper;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.UserHealthGoal;

/**
 * ユーザ健康目標の検索・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface UserHealthGoalMapper {

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(UserHealthGoal row);

    /**
     * 主キーで指定した行の主キー以外の列を更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKey(UserHealthGoal row);

    /**
     * ユーザの有効な健康目標を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 検索結果。該当しない場合はnull
     */
    UserHealthGoal findActiveBySeqUserId(@Param("seqUserId") Long seqUserId);
}
