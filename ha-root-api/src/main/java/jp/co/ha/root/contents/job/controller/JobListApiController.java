package jp.co.ha.root.contents.job.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.job.request.JobListApiRequest;
import jp.co.ha.root.contents.job.response.JobListApiResponse;
import jp.co.ha.root.contents.job.service.JobListApiService;

/**
 * Job履歴情報一覧取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class JobListApiController
        extends BaseRootApiController<JobListApiRequest, JobListApiResponse> {

    /** バッチジョブの実行履歴とページ情報を用意するサービス */
    private final JobListApiService jobListApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param jobListApiService
     *     バッチジョブの実行履歴とページ情報を用意するサービス
     */
    public JobListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, JobListApiService jobListApiService) {
        super(applicationProperties, slack);
        this.jobListApiService = jobListApiService;
    }

    /**
     * 一覧取得
     *
     * @param request
     *     Job履歴情報一覧取得APIリクエスト
     * @param page
     *     取得対象ページ
     * @return Job履歴情報一覧取得APIレスポンス
     */
    @GetMapping(value = "job")
    public ResponseEntity<JobListApiResponse> list(JobListApiRequest request,
            @RequestParam(name = "page", required = true, defaultValue = "0") @Decimal(min = "0", message = "page is positive") Integer page) {

        // ページング情報を取得(1ページあたりの表示件数はapplication-${env}.ymlより取得)
        Pageable pageable = PagingViewFactory.getPageable(page,
                applicationProperties.jobPage());

        JobListApiResponse response = getSuccessResponse();
        response.setJobList(jobListApiService.getJobList(pageable));
        response.setPaging(jobListApiService.getPagingView(pageable));

        return ResponseEntity.ok(response);
    }

    @Override
    protected JobListApiResponse getResponse() {
        return new JobListApiResponse();
    }

}
