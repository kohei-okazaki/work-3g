package jp.co.ha.root.contents.note.service;

/**
 * 管理メモ削除 API からの削除依頼の受付。
 *
 * @version 1.0.0
 */
public interface NoteDeleteApiService {

    /**
     * ノートを削除する。
     *
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @return 対象があれば true
     */
    boolean delete(Long seqRootUserNoteInfoId);
}
