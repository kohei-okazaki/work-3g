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
     * @param ownerId
     *     セッションで認証した管理者ログインID
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @return 本人のメモがあれば true
     */
    boolean delete(Long ownerId, Long seqRootUserNoteInfoId);
}
