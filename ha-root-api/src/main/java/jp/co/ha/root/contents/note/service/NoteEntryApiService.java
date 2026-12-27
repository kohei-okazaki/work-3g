package jp.co.ha.root.contents.note.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.note.service.NoteManagementService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.note.request.NoteEntryApiRequest;

/**
 * 管理メモ登録リクエストの変換。
 *
 * @version 1.0.0
 */
@Service
public class NoteEntryApiService {

    /** 管理メモの登録 */
    private final NoteManagementService noteManagementService;

    /**
     * 管理メモの登録を行う業務サービスを受け取る。
     *
     * @param noteManagementService
     *     管理メモの登録
     */
    NoteEntryApiService(NoteManagementService noteManagementService) {
        this.noteManagementService = noteManagementService;
    }

    /**
     * ノートを登録する。
     *
     * @param request
     *     登録内容
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void entry(NoteEntryApiRequest request) throws BaseException {
        noteManagementService.create(request.getSeqRootLoginInfoId(), request.getTitle(), request.getDetail());
    }
}
