package jp.co.ha.root.contents.note.controller;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.note.request.NoteDeleteApiRequest;
import jp.co.ha.root.contents.note.response.NoteDeleteApiResponse;
import jp.co.ha.root.contents.note.service.NoteDeleteApiService;

/**
 * メモ削除APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NoteDeleteApiController
        extends BaseRootApiController<NoteDeleteApiRequest, NoteDeleteApiResponse> {

    /** ノートの入出力 */
    private final NoteDeleteApiService noteDeleteApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param noteDeleteApiService
     *     ノートの入出力
     */
    NoteDeleteApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            NoteDeleteApiService noteDeleteApiService) {
        super(applicationProperties, slack);
        this.noteDeleteApiService = noteDeleteApiService;
    }

    /**
     * メモ情報削除処理
     *
     * @param request
     *     メモ情報削除APIリクエスト
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @param principal
     *     セッションで認証した所有者
     * @return メモ情報削除APIレスポンス
     */
    @DeleteMapping(value = "note/{seq_root_user_note_info_id}")
    public ResponseEntity<NoteDeleteApiResponse> delete(NoteDeleteApiRequest request,
            @PathVariable(name = "seq_root_user_note_info_id", required = true) Long seqRootUserNoteInfoId,
            Principal principal) {
        if (!noteDeleteApiService.delete(Long.valueOf(principal.getName()), seqRootUserNoteInfoId)) {
            return ResponseEntity.badRequest().body(getErrorResponse("note_info is not found"));
        }
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected NoteDeleteApiResponse getResponse() {
        return new NoteDeleteApiResponse();
    }

}
