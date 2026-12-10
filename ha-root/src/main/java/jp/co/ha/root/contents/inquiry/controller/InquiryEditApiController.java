package jp.co.ha.root.contents.inquiry.controller;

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
import jp.co.ha.root.contents.inquiry.request.InquiryEditApiRequest;
import jp.co.ha.root.contents.inquiry.response.InquiryEditApiResponse;
import jp.co.ha.root.contents.inquiry.service.InquiryService;

/**
 * 問い合わせ情報編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class InquiryEditApiController
        extends BaseRootApiController<InquiryEditApiRequest, InquiryEditApiResponse> {

    /** 問い合わせの存在を確認し、対応状況を更新するサービス */
    private final InquiryService service;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param service
     *     問い合わせの存在を確認し、対応状況を更新するサービス
     */
    public InquiryEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, InquiryService service) {
        super(applicationProperties, slack);
        this.service = service;
    }

    /**
     * 問い合わせ情報編集
     *
     * @param seqInquriyMngId
     *     問い合わせ情報管理ID
     * @param request
     *     問い合わせ情報編集APIリクエスト
     * @return 問い合わせ情報編集APIレスポンス
     * @throws BaseException
     *     API呼び出しに失敗した場合
     */
    @PutMapping(value = "inquiry/{seq_inquriy_mng_id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<InquiryEditApiResponse> edit(
            @PathVariable(name = "seq_inquriy_mng_id", required = true) Long seqInquriyMngId,
            @Valid @RequestBody InquiryEditApiRequest request) throws BaseException {

        if (!service.existInquiryManagement(seqInquriyMngId)) {
            // 問い合わせ情報管理IDがDBに存在しない場合
            return ResponseEntity.badRequest()
                    .body(getErrorResponse(
                            "inquriy_management is not found. seq_inquriy_mng_id="
                                    + seqInquriyMngId));
        }

        // 問い合わせ管理情報更新
        service.updateStatusById(seqInquriyMngId, request);

        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected InquiryEditApiResponse getResponse() {
        return new InquiryEditApiResponse();
    }

}
