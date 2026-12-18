package jp.co.ha.db.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.db.entity.custom.CustomJobData;

/**
 * 標準のジョブ照会では取得できない実行単位のページと起動引数、日次分析対象を取得する。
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
