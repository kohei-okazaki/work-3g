package jp.co.ha.root.contents.note.service;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.note.request.NoteEditApiRequest;
import jp.co.ha.root.contents.note.request.NoteEntryApiRequest;
import jp.co.ha.root.contents.note.response.NoteListApiResponse;

/**
 * ノートのリクエスト変換とページ表示。
 *
 * @version 1.0.0
 */
public interface NoteService {

    /**
     * ノートを登録する。
     *
     * @param request
     *     登録内容
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void entry(NoteEntryApiRequest request) throws BaseException;

    /**
     * ノートを編集する。
     *
     * @param id
     *     ノート ID
     * @param request
     *     編集内容
     * @return 対象があれば true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean edit(Long id, NoteEditApiRequest request) throws BaseException;

    /**
     * ノートを削除する。
     *
     * @param id
     *     ノート ID
     * @return 対象があれば true
     */
    boolean delete(Long id);

    /**
     * ノート一覧をページ単位で設定する。
     *
     * @param seqLoginId
     *     管理者 ID
     * @param pageable
     *     取得範囲
     * @param response
     *     設定先
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void list(Long seqLoginId, Pageable pageable, NoteListApiResponse response)
            throws BaseException;
}
