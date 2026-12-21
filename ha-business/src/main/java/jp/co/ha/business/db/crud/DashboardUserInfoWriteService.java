package jp.co.ha.business.db.crud;

import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 利用者の書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface DashboardUserInfoWriteService {

    /**
     * ユーザ情報を登録する
     *
     * @param entity
     *     ユーザ情報
     */
    void create(DashboardUserInfo entity);

    /**
     * 指定したユーザ情報を更新する
     *
     * @param entity
     *     ユーザ情報
     */
    void update(DashboardUserInfo entity);

    /**
     * 指定したユーザ情報を更新する<br>
     * null項目は更新しない
     *
     * @param entity
     *     ユーザ情報
     */
    void updateSelectiveById(DashboardUserInfo entity);
}
