package jp.co.ha.root.contents.note.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.note.service.NoteManagementService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.note.request.NoteEditApiRequest;
import jp.co.ha.root.contents.note.service.NoteEditApiService;

/**
 * 管理メモ編集リクエストの変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class NoteEditApiServiceImpl implements NoteEditApiService {

    /** 管理メモの編集 */
    private final NoteManagementService noteManagementService;

    /**
     * 管理メモの編集を行う業務サービスを受け取る。
     *
     * @param noteManagementService
     *     管理メモの編集
     */
    NoteEditApiServiceImpl(NoteManagementService noteManagementService) {
        this.noteManagementService = noteManagementService;
    }

    @Override
    public boolean edit(Long ownerId, Long seqRootUserNoteInfoId, NoteEditApiRequest request) throws BaseException {
        return noteManagementService.edit(ownerId, seqRootUserNoteInfoId, request.getTitle(), request.getDetail());
    }
}
