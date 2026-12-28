package jp.co.ha.root.contents.job.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.job.service.BatchJobSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.db.dto.CustomJobData;
import jp.co.ha.root.contents.job.response.JobListApiResponse.Job;
import jp.co.ha.root.contents.job.response.JobListApiResponse.JobParameter;

/**
 * Jobサービス
 * 
 * @version 1.0.0
 */
@Service
public class JobListApiService {

    /** バッチジョブの実行履歴とページ分割に必要な総件数を取得するサービス */
    private final BatchJobSearchService batchJobSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param batchJobSearchService
     *     バッチジョブの実行履歴とページ分割に必要な総件数を取得するサービス
     */
    public JobListApiService(BatchJobSearchService batchJobSearchService) {
        this.batchJobSearchService = batchJobSearchService;
    }

    /**
     * Job履歴情報リストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return Job履歴情報リスト
     */
    public List<Job> getJobList(Pageable pageable) {

        SelectOption selectOption = new SelectOptionBuilder()
                .pageable(pageable)
                .build();

        Map<Long, Job> jobMap = new LinkedHashMap<>();

        for (CustomJobData jobEntity : batchJobSearchService.findAll(selectOption)) {

            Job job = jobMap.computeIfAbsent(jobEntity.jobInstanceId(), jobInstanceId -> {
                Job first = new Job();
                first.setJobInstanceId(jobInstanceId);
                first.setStartTime(jobEntity.startTime());
                first.setEndTime(jobEntity.endTime());
                first.setStatus(jobEntity.status());
                first.setJobName(jobEntity.jobName());
                return first;
            });
            if (hasParam(jobEntity)) {
                if (job.getParameterList() == null) {
                    job.setParameterList(new ArrayList<>());
                }
                JobParameter parameter = new JobParameter();
                parameter.setName(jobEntity.parameterName());
                parameter.setValue(jobEntity.parameterValue());
                job.getParameterList().add(parameter);
            }
        }
        return jobMap.values().stream().toList();
    }

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return バッチ実行履歴一覧の総件数とページ情報
     */
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "job?page", batchJobSearchService.count());
    }

    /**
     * バッチ起動時の引数存在チェック
     *
     * @param jobEntity
     *     バッチ起動履歴Entity
     * @return 引数指定ありの場合True。それ以外の場合False
     */
    private boolean hasParam(CustomJobData jobEntity) {
        return BeanUtil.notNull(jobEntity.parameterName())
                || BeanUtil.notNull(jobEntity.parameterValue());
    }

}
