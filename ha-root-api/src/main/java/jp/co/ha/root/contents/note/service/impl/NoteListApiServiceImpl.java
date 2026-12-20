package jp.co.ha.root.contents.note.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.note.service.NoteManagementService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.root.contents.note.response.NoteListApiResponse;
import jp.co.ha.root.contents.note.response.NoteListApiResponse.Note;
import jp.co.ha.root.contents.note.service.NoteListApiService;

/**
 * 管理メモ一覧の取得条件と応答の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class NoteListApiServiceImpl implements NoteListApiService {

    /** 管理メモの検索 */
    private final NoteManagementService noteManagementService;

    /**
     * 管理メモの検索を行う業務サービスを受け取る。
     *
     * @param noteManagementService
     *     管理メモの検索
     */
    NoteListApiServiceImpl(NoteManagementService noteManagementService) {
        this.noteManagementService = noteManagementService;
    }

    @Override
    public void list(Long seqLoginId, Pageable pageable, NoteListApiResponse response)
            throws BaseException {
        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_ROOT_USER_NOTE_INFO_ID", DESC)
                .pageable(pageable)
                .build();

        // 管理者サイトユーザメモ情報リストを取得
        List<RootUserNoteInfo> list = noteManagementService
                .find(seqLoginId, selectOption);

        List<Note> noteList = new ArrayList<>();
        for (RootUserNoteInfo entity : list) {
            Note note = new Note();
            BeanUtil.copy(entity, note);
            note.setDetail(noteManagementService.detail(entity));
            noteList.add(note);
        }

        PagingView paging = PagingViewFactory.getPageView(pageable, "apidata?page",
                noteManagementService.count(seqLoginId));

        response.setNoteList(noteList);
        response.setPaging(paging);
    }
}
