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
import jp.co.ha.root.contents.note.request.NoteEditApiRequest;
import jp.co.ha.root.contents.note.request.NoteEntryApiRequest;
import jp.co.ha.root.contents.note.response.NoteListApiResponse;
import jp.co.ha.root.contents.note.response.NoteListApiResponse.Note;
import jp.co.ha.root.contents.note.service.NoteService;

/**
 * ノートのリクエスト変換とページ表示の実装。
 *
 * @version 1.0.0
 */
@Service
public class NoteServiceImpl implements NoteService {

    /** ノートの管理 */
    private final NoteManagementService notes;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param notes
     *     ノートの管理
     */
    NoteServiceImpl(NoteManagementService notes) {
        this.notes = notes;
    }

    @Override
    public void entry(NoteEntryApiRequest request) throws BaseException {
        notes.create(request.getSeqRootLoginInfoId(), request.getTitle(), request.getDetail());
    }

    @Override
    public boolean edit(Long id, NoteEditApiRequest request) throws BaseException {
        return notes.edit(id, request.getTitle(), request.getDetail());
    }

    @Override
    public boolean delete(Long id) {
        return notes.delete(id);
    }

    @Override
    public void list(Long seqLoginId, Pageable pageable, NoteListApiResponse response)
            throws BaseException {
        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_ROOT_USER_NOTE_INFO_ID", DESC)
                .pageable(pageable)
                .build();

        // 管理者サイトユーザメモ情報リストを取得
        List<RootUserNoteInfo> list = notes
                .find(seqLoginId, selectOption);

        List<Note> noteList = new ArrayList<>();
        for (RootUserNoteInfo entity : list) {
            Note note = new Note();
            BeanUtil.copy(entity, note);
            note.setDetail(notes.detail(entity));
            noteList.add(note);
        }

        PagingView paging = PagingViewFactory.getPageView(pageable, "apidata?page",
                notes.count(seqLoginId));


        response.setNoteList(noteList);
        response.setPaging(paging);

    }
}
