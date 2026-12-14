package jp.co.ha.root.contents.tools.controller;

import static jp.co.ha.common.db.SelectOption.SortType.ASC;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.read.InquiryStatusMtSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.tools.request.InquiryStatusMtListApiRequest;
import jp.co.ha.root.contents.tools.response.InquiryStatusMtListApiResponse;

/**
 * 問い合わせステータスマスタリスト取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class InquiryStatusMtListApiController extends
        BaseRootApiController<InquiryStatusMtListApiRequest, InquiryStatusMtListApiResponse> {

    /** 問い合わせステータスソート順 - SelectOption */
    private static final SelectOption SELECT_OPTION = new SelectOptionBuilder()
            .orderBy("INQUIRY_STATUS", ASC).build();
    /** 問い合わせの編集画面で選択できる対応状況を取得するサービス */
    private final InquiryStatusMtSearchService service;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param service
     *     問い合わせの編集画面で選択できる対応状況を取得するサービス
     */
    public InquiryStatusMtListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, InquiryStatusMtSearchService service) {
        super(applicationProperties, slack);
        this.service = service;
    }

    /**
     * 問い合わせステータスマスタリスト取得
     *
     * @param request
     *     問い合わせステータスマスタリスト取得APIリクエスト
     * @return 問い合わせステータスマスタリスト取得APIレスポンス
     */
    @GetMapping(value = "inquiry/status")
    public ResponseEntity<InquiryStatusMtListApiResponse> get(
            InquiryStatusMtListApiRequest request) {

        List<InquiryStatusMt> list = service.findAll(SELECT_OPTION);
        InquiryStatusMtListApiResponse response = getSuccessResponse();

        response.setStatuses(list.stream().map(e -> {
            InquiryStatusMtListApiResponse.Status status = new InquiryStatusMtListApiResponse.Status();
            status.setLabel(e.getName());
            status.setValue(e.getInquiryStatus());
            return status;
        }).collect(Collectors.toList()));

        return ResponseEntity.ok(response);

    }

    @Override
    protected InquiryStatusMtListApiResponse getResponse() {
        return new InquiryStatusMtListApiResponse();
    }

}
