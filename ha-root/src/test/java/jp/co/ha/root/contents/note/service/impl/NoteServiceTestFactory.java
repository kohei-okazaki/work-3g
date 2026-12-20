package jp.co.ha.root.contents.note.service.impl;

import static org.springframework.beans.BeanUtils.*;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.RootUserNoteInfoSearchService;
import jp.co.ha.business.db.crud.RootUserNoteInfoWriteService;
import jp.co.ha.business.note.service.NoteManagementService;
import jp.co.ha.business.note.service.impl.NoteManagementServiceImpl;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.root.contents.note.service.NoteDeleteApiService;
import jp.co.ha.root.contents.note.service.NoteEditApiService;
import jp.co.ha.root.contents.note.service.NoteEntryApiService;
import jp.co.ha.root.contents.note.service.NoteListApiService;

/**
 * ノート API のテストに共通の業務サービスを組み立てる。
 *
 * @version 1.0.0
 */
public final class NoteServiceTestFactory {

    /** 対象の操作から呼び出す業務サービス */
    private final NoteManagementService noteManagementService;

    /**
     * データ操作と外部送信先をテスト用に差し替えて業務サービスを生成する。
     *
     * @param rootUserNoteInfoWriteService
     *     メモの書き込み
     * @param rootUserNoteInfoSearchService
     *     メモの検索
     * @param s3
     *     本文の保存先
     * @param slack
     *     通知先
     */
    public NoteServiceTestFactory(RootUserNoteInfoWriteService rootUserNoteInfoWriteService,
            RootUserNoteInfoSearchService rootUserNoteInfoSearchService, AwsS3Component s3,
            SlackApiComponent slack) {
        this(instantiateClass(getResolvableConstructor(NoteManagementServiceImpl.class),
                rootUserNoteInfoWriteService, rootUserNoteInfoSearchService, s3, slack));
    }

    /**
     * 各操作で共有する業務サービスを設定する。
     *
     * @param noteManagementService
     *     テスト対象の管理メモ業務サービス
     */
    private NoteServiceTestFactory(NoteManagementService noteManagementService) {
        this.noteManagementService = noteManagementService;
    }

    /**
     * 管理メモの一覧表示を業務サービスに接続する。
     *
     * @return 一覧表示 API のサービス
     */
    public NoteListApiService list() {
        return new NoteListApiServiceImpl(noteManagementService);
    }

    /**
     * 管理メモの新規登録を業務サービスに接続する。
     *
     * @return 新規登録 API のサービス
     */
    public NoteEntryApiService entry() {
        return new NoteEntryApiServiceImpl(noteManagementService);
    }

    /**
     * 管理メモの編集を業務サービスに接続する。
     *
     * @return 編集 API のサービス
     */
    public NoteEditApiService edit() {
        return new NoteEditApiServiceImpl(noteManagementService);
    }

    /**
     * 管理メモの削除を業務サービスに接続する。
     *
     * @return 削除 API のサービス
     */
    public NoteDeleteApiService delete() {
        return new NoteDeleteApiServiceImpl(noteManagementService);
    }
}
