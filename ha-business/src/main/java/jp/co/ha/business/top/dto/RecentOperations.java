package jp.co.ha.business.top.dto;

import java.util.List;

import jp.co.ha.db.dto.RecentApiError;
import jp.co.ha.db.dto.RecentInquiry;
import jp.co.ha.db.dto.RecentJobExecution;

/**
 * 同じ読取トランザクションで取得した直近の運用情報。
 *
 * @param inquiries
 *     問い合わせの概要
 * @param jobs
 *     ジョブ実行単位の履歴
 * @param apiErrors
 *     エラーが確定した通信
 * @version 1.0.0
 */
public record RecentOperations(List<RecentInquiry> inquiries, List<RecentJobExecution> jobs,
        List<RecentApiError> apiErrors) {

    /**
     * 検索結果の並びと内容を変更できないようにする。
     *
     * @param inquiries
     *     問い合わせの概要
     * @param jobs
     *     ジョブ実行単位の履歴
     * @param apiErrors
     *     エラーが確定した通信
     */
    public RecentOperations {
        inquiries = List.copyOf(inquiries);
        jobs = List.copyOf(jobs);
        apiErrors = List.copyOf(apiErrors);
    }
}
