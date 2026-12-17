package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.entity.UserHealthGoalExample;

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
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<UserHealthGoal> selectByExample(UserHealthGoalExample example);

    /**
     * 主キーで指定した行の主キー以外の列を更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKey(UserHealthGoal row);
}
