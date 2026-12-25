package jp.co.ha.db.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.springframework.data.domain.Pageable;

import jp.co.ha.db.dto.CustomJobData;
import jp.co.ha.db.dto.RecentJobExecution;

/**
 * 標準のジョブ照会では取得できない実行単位のページと起動引数、日次分析対象、運用集計を取得する。
 *
 * @version 1.0.0
 */
public interface BatchJobExecutionMapper {

    /**
     * Batch起動履歴リストを検索する
     *
     * @param pageable
     *     起動履歴の取得位置と件数を指定するページ条件
     * @return Batch起動履歴リスト
     */
    List<CustomJobData> selectPageable(Pageable pageable);

    /**
     * 件数を取得
     *
     * @return 件数
     */
    long count();

    /**
     * 期間内に FAILED で終了したジョブを実行 ID 単位で数える。
     *
     * @param from
     *     終了日時の下限（含む）
     * @param toExclusive
     *     終了日時の上限（含まない）
     * @return 異常終了した実行の件数
     */
    long countFailedBetween(@Param("from") LocalDateTime from,
            @Param("toExclusive") LocalDateTime toExclusive);

    /**
     * 実行中を含め、開始日時と実行 ID の降順でジョブの実行履歴を取得する。
     *
     * @param limit
     *     最大件数
     * @return ジョブ実行単位の一覧
     */
    List<RecentJobExecution> findRecentExecutions(@Param("limit") int limit);

    /**
     * ページングされたBatch起動履歴リストを検索する
     *
     * @param from
     *     登録日時(開始)
     * @param to
     *     登録日時(終了)
     * @return Batch起動履歴リスト
     */
    List<CustomJobData> selectByCreateTime(LocalDateTime from, LocalDateTime to);
}
