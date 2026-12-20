package jp.co.ha.business.db.crud;

import jp.co.ha.db.entity.RootLoginInfo;

/**
 * 管理者ログイン情報の書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface RootLoginInfoWriteService {

    /**
     * 指定した管理者サイトユーザログイン情報を登録する
     *
     * @param entity
     *     管理者サイトユーザログイン情報
     */
    void create(RootLoginInfo entity);

    /**
     * 管理者サイトユーザログイン情報を更新する
     *
     * @param entity
     *     管理者サイトユーザログイン情報
     */
    void update(RootLoginInfo entity);
}
