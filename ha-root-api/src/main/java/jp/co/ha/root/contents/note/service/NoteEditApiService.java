package jp.co.ha.root.contents.note.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.note.service.NoteManagementService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.note.request.NoteEditApiRequest;

/**
 * 管理メモ編集リクエストの変換。
 *
 * @version 1.0.0
 */
@Service
public class NoteEditApiService {

    /** 管理メモの編集 */
    private final NoteManagementService noteManagementService;

    /**
     * 管理メモの編集を行う業務サービスを受け取る。
     *
     * @param noteManagementService
     *     管理メモの編集
     */
    NoteEditApiService(NoteManagementService noteManagementService) {
        this.noteManagementService = noteManagementService;
    }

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
    public boolean edit(Long ownerId, Long seqRootUserNoteInfoId, NoteEditApiRequest request) throws BaseException {
        return noteManagementService.edit(ownerId, seqRootUserNoteInfoId, request.getTitle(), request.getDetail());
    }
}
