package jp.co.ha.root.contents.note.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.note.service.NoteManagementService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.note.request.NoteEntryApiRequest;
import jp.co.ha.root.contents.note.service.NoteEntryApiService;

/**
 * 管理メモ登録リクエストの変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class NoteEntryApiServiceImpl implements NoteEntryApiService {

    /** 管理メモの登録 */
    private final NoteManagementService noteManagementService;

    /**
     * 管理メモの登録を行う業務サービスを受け取る。
     *
     * @param noteManagementService
     *     管理メモの登録
     */
    NoteEntryApiServiceImpl(NoteManagementService noteManagementService) {
        this.noteManagementService = noteManagementService;
    }

    @Override
    public void entry(NoteEntryApiRequest request) throws BaseException {
        noteManagementService.create(request.getSeqRootLoginInfoId(), request.getTitle(), request.getDetail());
    }
}
