package jp.co.ha.root.contents.note.controller;

import java.security.Principal;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.note.request.NoteEditApiRequest;
import jp.co.ha.root.contents.note.response.NoteEditApiResponse;
import jp.co.ha.root.contents.note.service.NoteEditApiService;

/**
 * メモ編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NoteEditApiController
        extends BaseRootApiController<NoteEditApiRequest, NoteEditApiResponse> {

    /** ノートの入出力 */
    private final NoteEditApiService noteEditApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param noteEditApiService
     *     ノートの入出力
     */
    NoteEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            NoteEditApiService noteEditApiService) {
        super(applicationProperties, slack);
        this.noteEditApiService = noteEditApiService;
    }

    /**
     * メモ情報編集
     *
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @param request
     *     メモ情報編集APIリクエスト
     * @param principal
     *     セッションで認証した所有者
     * @return メモ情報編集APIレスポンス
     * @throws BaseException
     *     API呼び出しに失敗した場合
     */
    @PutMapping(value = "note/{seq_root_user_note_info_id}", produces = {
            MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<NoteEditApiResponse> edit(
            @PathVariable(name = "seq_root_user_note_info_id", required = true) Long seqRootUserNoteInfoId,
            @Valid @RequestBody NoteEditApiRequest request, Principal principal) throws BaseException {
        if (!noteEditApiService.edit(Long.valueOf(principal.getName()), seqRootUserNoteInfoId, request)) {
            return ResponseEntity.badRequest().body(getErrorResponse("note_info is not found"));
        }
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected NoteEditApiResponse getResponse() {
        return new NoteEditApiResponse();
    }

}
