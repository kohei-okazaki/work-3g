package jp.co.ha.root.contents.note.controller;

import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.read.RootUserNoteInfoSearchService;
import jp.co.ha.business.db.crud.update.RootUserNoteInfoUpdateService;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.news.request.NewsDeleteApiRequest;
import jp.co.ha.root.contents.note.request.NoteDeleteApiRequest;
import jp.co.ha.root.contents.note.response.NoteDeleteApiResponse;

/**
 * メモ削除APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NoteDeleteApiController
        extends BaseRootApiController<NoteDeleteApiRequest, NoteDeleteApiResponse> {

    /** 削除対象のメモを ID で検索するサービス */
    private final RootUserNoteInfoSearchService searchService;
    /** メモの削除フラグを保存するサービス */
    private final RootUserNoteInfoUpdateService updateService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param searchService
     *     削除対象のメモを ID で検索するサービス
     * @param updateService
     *     メモの削除フラグを保存するサービス
     */
    public NoteDeleteApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, RootUserNoteInfoSearchService searchService,
            RootUserNoteInfoUpdateService updateService) {
        super(applicationProperties, slack);
        this.searchService = searchService;
        this.updateService = updateService;
    }

    /**
     * メモ情報削除処理
     *
     * @param request
     *     メモ情報削除APIリクエスト
     * @param seqRootUserNoteInfoId
     *     管理者サイトユーザメモ情報ID
     * @return メモ情報削除APIレスポンス
     */
    @DeleteMapping(value = "note/{seq_root_user_note_info_id}")
    public ResponseEntity<NoteDeleteApiResponse> delete(NewsDeleteApiRequest request,
            @PathVariable(name = "seq_root_user_note_info_id", required = true) Long seqRootUserNoteInfoId) {

        // 管理者サイトユーザメモ情報を検索
        Optional<RootUserNoteInfo> optional = searchService
                .findById(Long.valueOf(seqRootUserNoteInfoId));
        if (!optional.isPresent()) {
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("note_info is not found"));
        }

        // メモ情報を論理削除
        RootUserNoteInfo entity = optional.get();
        entity.setDeleteFlag(true);
        updateService.updateById(entity);

        // Slack通知
        slack.send(ContentType.ROOT,
                "メモ情報ID=" + seqRootUserNoteInfoId + ", S3キー=" + entity.getS3Key()
                        + "を削除.");

        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected NoteDeleteApiResponse getResponse() {
        return new NoteDeleteApiResponse();
    }

}
