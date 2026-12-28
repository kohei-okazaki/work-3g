package jp.co.ha.root.contents.note.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.note.service.NoteManagementService;

/**
 * 管理メモ削除 API からの削除依頼の受付。
 *
 * @version 1.0.0
 */
@Service
public class NoteDeleteApiService {

    /** 管理メモの削除 */
    private final NoteManagementService noteManagementService;

    /**
     * 管理メモの削除を行う業務サービスを受け取る。
     *
     * @param noteManagementService
     *     管理メモの削除
     */
    NoteDeleteApiService(NoteManagementService noteManagementService) {
        this.noteManagementService = noteManagementService;
    }

    /**
     * ノートを削除する。
     *
     * @param ownerId
     *     セッションで認証した管理者ログインID
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @return 本人のメモがあれば true
     */
    public boolean delete(Long ownerId, Long seqRootUserNoteInfoId) {
        return noteManagementService.delete(ownerId, seqRootUserNoteInfoId);
    }
}
