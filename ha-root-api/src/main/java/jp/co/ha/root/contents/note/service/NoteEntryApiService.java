package jp.co.ha.root.contents.note.service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.note.request.NoteEntryApiRequest;

/**
 * 管理メモ登録リクエストの変換。
 *
 * @version 1.0.0
 */
public interface NoteEntryApiService {

    /**
     * ノートを登録する。
     *
     * @param request
     *     登録内容
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void entry(NoteEntryApiRequest request) throws BaseException;
}
