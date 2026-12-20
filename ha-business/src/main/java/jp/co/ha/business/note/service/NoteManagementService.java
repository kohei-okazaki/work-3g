package jp.co.ha.business.note.service;

import java.util.List;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.RootUserNoteInfo;

/**
 * 管理者ノートと本文の管理。
 *
 * @version 1.0.0
 */
public interface NoteManagementService {

    /**
     * ノート本文、管理情報、通知の順に処理する。
     *
     * @param loginId
     *     管理者 ID
     * @param title
     *     タイトル
     * @param detail
     *     本文
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void create(Long loginId, String title, String detail) throws BaseException;

    /**
     * 登録済みのノートのタイトルと本文を変更する。
     *
     * @param id
     *     ノート ID
     * @param title
     *     タイトル
     * @param detail
     *     本文
     * @return 対象があれば true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean edit(Long id, String title, String detail) throws BaseException;

    /**
     * ノートを論理削除する。
     *
     * @param id
     *     ノート ID
     * @return 対象があれば true
     */
    boolean delete(Long id);

    /**
     * 管理者のノートを検索する。
     *
     * @param id
     *     管理者 ID
     * @param option
     *     並び順と取得範囲
     * @return ノート一覧
     */
    List<RootUserNoteInfo> find(Long id, SelectOption option);

    /**
     * 管理者のノートを集計する。
     *
     * @param id
     *     管理者 ID
     * @return 件数
     */
    long count(Long id);

    /**
     * ノートの本文を取得する。
     *
     * @param note
     *     管理情報
     * @return 本文
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    String detail(RootUserNoteInfo note) throws BaseException;
}
