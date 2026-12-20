package jp.co.ha.root.contents.note.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.note.service.NoteManagementService;
import jp.co.ha.root.contents.note.service.NoteDeleteApiService;

/**
 * 管理メモ削除 API からの削除依頼の受付の実装。
 *
 * @version 1.0.0
 */
@Service
public class NoteDeleteApiServiceImpl implements NoteDeleteApiService {

    /** 管理メモの削除 */
    private final NoteManagementService noteManagementService;

    /**
     * 管理メモの削除を行う業務サービスを受け取る。
     *
     * @param noteManagementService
     *     管理メモの削除
     */
    NoteDeleteApiServiceImpl(NoteManagementService noteManagementService) {
        this.noteManagementService = noteManagementService;
    }

    @Override
    public boolean delete(Long ownerId, Long seqRootUserNoteInfoId) {
        return noteManagementService.delete(ownerId, seqRootUserNoteInfoId);
    }
}
