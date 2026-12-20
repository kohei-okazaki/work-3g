package jp.co.ha.business.db.crud;

import jp.co.ha.db.entity.RootUserNoteInfo;

/**
 * 管理者ノートの書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface RootUserNoteInfoWriteService {

    /**
     * 管理者サイトユーザメモ情報を登録する
     *
     * @param entity
     *     管理者サイトユーザメモ情報
     */
    void create(RootUserNoteInfo entity);

    /**
     * 管理者サイトユーザメモ情報を更新する<br>
     * null項目は更新しない
     *
     * @param entity
     *     管理者サイトユーザメモ情報
     */
    void updateById(RootUserNoteInfo entity);
}
