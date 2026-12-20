package jp.co.ha.root.contents.job.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.util.PagingView;
import jp.co.ha.root.contents.job.response.JobListApiResponse.Job;

/**
 * JobAPIサービスインターフェース
 * 
 * @version 1.0.0
 */
public interface JobListApiService {

    /**
     * Job履歴情報リストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return Job履歴情報リスト
     */
    List<Job> getJobList(Pageable pageable);

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return バッチ実行履歴一覧の総件数とページ情報
     */
    PagingView getPagingView(Pageable pageable);

}
