package jp.co.ha.root.contents.note.controller;

import java.util.Optional;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.read.RootUserNoteInfoSearchService;
import jp.co.ha.business.db.crud.update.RootUserNoteInfoUpdateService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.note.request.NoteEditApiRequest;
import jp.co.ha.root.contents.note.response.NoteEditApiResponse;

/**
 * メモ編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NoteEditApiController
        extends BaseRootApiController<NoteEditApiRequest, NoteEditApiResponse> {

    /** 編集対象のメモを ID で取得するサービス */
    private final RootUserNoteInfoSearchService searchService;
    /** 管理者のメモのタイトルを管理情報に保存するサービス */
    private final RootUserNoteInfoUpdateService updateService;
    /** 編集後のメモ本文で S3 の既存ファイルを更新するコンポーネント */
    private final AwsS3Component s3;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param searchService
     *     編集対象のメモを ID で取得するサービス
     * @param updateService
     *     管理者のメモのタイトルを管理情報に保存するサービス
     * @param s3
     *     編集後のメモ本文で S3 の既存ファイルを更新するコンポーネント
     */
    NoteEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, RootUserNoteInfoSearchService searchService,
            RootUserNoteInfoUpdateService updateService, AwsS3Component s3) {
        super(applicationProperties, slack);
        this.searchService = searchService;
        this.updateService = updateService;
        this.s3 = s3;
    }

    /**
     * メモ情報編集
     *
     * @param seqRootUserNoteInfoId
     *     管理者サイトユーザメモ情報ID
     * @param request
     *     メモ情報編集APIリクエスト
     * @return メモ情報編集APIレスポンス
     * @throws BaseException
     *     API呼び出しに失敗した場合
     */
    @PutMapping(value = "note/{seq_root_user_note_info_id}", produces = {
            MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<NoteEditApiResponse> edit(
            @PathVariable(name = "seq_root_user_note_info_id", required = true) Long seqRootUserNoteInfoId,
            @Valid @RequestBody NoteEditApiRequest request) throws BaseException {

        Optional<RootUserNoteInfo> optional = searchService
                .findById(Long.valueOf(seqRootUserNoteInfoId));
        if (!optional.isPresent()) {
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("note_info is not found"));
        }

        // 管理者サイトユーザメモ情報更新
        RootUserNoteInfo entity = new RootUserNoteInfo();
        entity.setSeqRootUserNoteInfoId(seqRootUserNoteInfoId);
        entity.setTitle(request.getTitle());
        updateService.updateById(entity);

        String s3Key = optional.get().getS3Key();
        // メモファイルの更新
        s3.putFile(s3Key, request.getDetail());

        // Slack通知
        slack.sendFile(ContentType.ROOT, request.getDetail().getBytes(), s3Key,
                "メモ編集", "メモ情報ID=" + seqRootUserNoteInfoId + ", S3キー=" + s3Key + "を編集.");

        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected NoteEditApiResponse getResponse() {
        return new NoteEditApiResponse();
    }

}
