package jp.co.ha.root.contents.note.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.note.request.NoteListApiRequest;
import jp.co.ha.root.contents.note.response.NoteListApiResponse;
import jp.co.ha.root.contents.note.service.NoteService;

/**
 * メモ一覧取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NoteListApiController
        extends BaseRootApiController<NoteListApiRequest, NoteListApiResponse> {

    /** ノートの入出力 */
    private final NoteService service;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param service
     *     ノートの入出力
     */
    NoteListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            NoteService service) {
        super(applicationProperties, slack);
        this.service = service;
    }

    /**
     * メモ一覧取得
     *
     * @param request
     *     メモ一覧取得APIリクエスト
     * @param seqLoginId
     *     ログインID
     * @param page
     *     ページ
     * @return メモ一覧取得APIレスポンス
     * @throws BaseException
     *     レスポンスの生成に失敗した場合
     */
    @GetMapping(value = "note")
    public ResponseEntity<NoteListApiResponse> index(NoteListApiRequest request,
            @RequestParam(name = "seq_login_id", required = true) Long seqLoginId,
            @RequestParam(name = "page", required = true, defaultValue = "0") @Decimal(min = "0", message = "page is positive") Integer page)
            throws BaseException {
        NoteListApiResponse response = getSuccessResponse();
        service.list(seqLoginId, PagingViewFactory.getPageable(page, applicationProperties.notePage()),
                response);
        return ResponseEntity.ok(response);
    }

    @Override
    protected NoteListApiResponse getResponse() {
        return new NoteListApiResponse();
    }

}
