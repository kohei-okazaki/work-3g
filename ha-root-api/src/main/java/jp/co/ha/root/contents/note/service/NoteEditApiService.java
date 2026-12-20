package jp.co.ha.root.contents.note.service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.note.request.NoteEditApiRequest;

/**
 * 管理メモ編集リクエストの変換。
 *
 * @version 1.0.0
 */
public interface NoteEditApiService {

    /**
     * ノートを編集する。
     *
     * @param ownerId
     *     セッションで認証した管理者ログインID
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @param request
     *     編集内容
     * @return 本人のメモがあれば true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean edit(Long ownerId, Long seqRootUserNoteInfoId, NoteEditApiRequest request) throws BaseException;
}
