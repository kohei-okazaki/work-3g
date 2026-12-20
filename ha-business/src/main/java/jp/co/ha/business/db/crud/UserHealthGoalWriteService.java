package jp.co.ha.business.db.crud;

import jp.co.ha.db.entity.UserHealthGoal;

/**
 * 利用者の健康目標の書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface UserHealthGoalWriteService {

    /**
     * ユーザ情報を登録する
     *
     * @param entity
     *     ユーザ情報
     */
    void create(UserHealthGoal entity);

    /**
     * ユーザ健康目標情報を論理削除する
     *
     * @param entity
     *     ユーザ健康目標情報
     */
    void updateDeleteFlag(UserHealthGoal entity);
}
