package jp.co.ha.db.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.entity.ApiLog;

/**
 * API通信ログの検索・件数取得・登録を行う。
 *
 * @version 1.0.0
 */
public interface ApiLogMapper {

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(ApiLog row);

    /**
     * 期間内の未削除のAPI通信ログを登録日時の昇順でバッチ用に抽出する。
     *
     * @param from
     *     登録日時の下限（含む）
     * @param to
     *     登録日時の上限（含む）
     * @param offset
     *     読み飛ばす件数
     * @param pageSize
     *     一度に取得する最大件数
     * @return 指定ページのAPI通信ログ
     */
    List<ApiLog> selectByRegDate(
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("_skiprows") int offset, @Param("_pagesize") int pageSize);

    /**
     * 未削除の通信ログを数える。IDがnullなら全件を対象とする。
     *
     * @param seqApiLogId
     *     API通信ログID
     * @return 該当件数
     */
    long countActive(@Param("seqApiLogId") Long seqApiLogId);

    /**
     * 未削除の通信ログを取得する。
     *
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<ApiLog> findActive(@Param("option") SelectOption option);

    /**
     * 保存期限を過ぎた論理削除済みの行を削除する。
     *
     * @param updateDate
     *     更新日時の上限（含む）
     * @return 削除件数
     */
    int deleteExpired(@Param("updateDate") LocalDateTime updateDate);
}
