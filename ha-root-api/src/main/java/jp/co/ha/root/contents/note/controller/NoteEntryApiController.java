package jp.co.ha.root.contents.note.controller;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.note.request.NoteEntryApiRequest;
import jp.co.ha.root.contents.note.response.NoteEntryApiResponse;
import jp.co.ha.root.contents.note.service.NoteEntryApiService;

/**
 * メモ登録APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NoteEntryApiController
        extends BaseRootApiController<NoteEntryApiRequest, NoteEntryApiResponse> {

    /** ノートの入出力 */
    private final NoteEntryApiService noteEntryApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param noteEntryApiService
     *     ノートの入出力
     */
    NoteEntryApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            NoteEntryApiService noteEntryApiService) {
        super(applicationProperties, slack);
        this.noteEntryApiService = noteEntryApiService;
    }

    /**
     * メモ登録処理
     *
     * @param request
     *     メモ登録APIリクエスト
     * @return メモ登録APIレスポンス
     * @throws BaseException
     *     メモ登録に失敗した場合
     */
    @PreAuthorize("#p0.seqRootLoginInfoId.toString() == authentication.name")
    @PostMapping(value = "note", produces = { MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<NoteEntryApiResponse> entry(
            @Valid @RequestBody NoteEntryApiRequest request) throws BaseException {
        noteEntryApiService.entry(request);
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected NoteEntryApiResponse getResponse() {
        return new NoteEntryApiResponse();
    }

}
