package jp.co.ha.root.contents.note.service.impl;

import static org.springframework.beans.BeanUtils.*;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.RootUserNoteInfoSearchService;
import jp.co.ha.business.db.crud.RootUserNoteInfoWriteService;
import jp.co.ha.business.note.service.impl.NoteManagementServiceImpl;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.root.contents.note.service.NoteService;

/**
 * ノート API のテストで画面用と業務用の Service を接続する。
 *
 * @version 1.0.0
 */
public final class NoteServiceTestFactory {

    /**
     * インスタンス化を禁止する。
     */
    private NoteServiceTestFactory() {
    }

    /**
     * 指定したデータ操作と外部サービスを使うノート API の Service を生成する。
     *
     * @param writes
     *     書き込み
     * @param search
     *     検索
     * @param storage
     *     本文の保存先
     * @param slack
     *     通知先
     * @return テスト対象の Service
     */
    public static NoteService create(RootUserNoteInfoWriteService writes,
            RootUserNoteInfoSearchService search, AwsS3Component storage, SlackApiComponent slack) {
        var notes = instantiateClass(getResolvableConstructor(NoteManagementServiceImpl.class),
                writes, search, storage, slack);
        return new NoteServiceImpl(notes);
    }
}
