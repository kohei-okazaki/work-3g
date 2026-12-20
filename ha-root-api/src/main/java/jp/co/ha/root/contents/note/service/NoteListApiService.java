package jp.co.ha.root.contents.note.service;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.note.response.NoteListApiResponse;

/**
 * 管理メモ一覧の取得条件と応答の変換。
 *
 * @version 1.0.0
 */
public interface NoteListApiService {

    /**
     * ノート一覧をページ単位で設定する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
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
