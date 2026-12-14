package jp.co.ha.db.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.session.RowBounds;

import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.ApiLogExample;
import jp.co.ha.db.entity.ApiLogKey;

/**
 * API通信ログの検索と更新を行う。
 *
 * @version 1.0.0
 */
public interface ApiLogMapper {

    /**
     * 条件に合う行を数える。
     *
     * @param example
     *     対象行の条件
     * @return 該当件数
     */
    long countByExample(ApiLogExample example);

    /**
     * 条件に合う行を物理削除する。
     *
     * @param example
     *     対象行の条件
     * @return 削除件数
     */
    int deleteByExample(ApiLogExample example);

    /**
     * 主キーで指定した行を物理削除する。
     *
     * @param key
     *     対象行の主キー
     * @return 削除件数
     */
    int deleteByPrimaryKey(ApiLogKey key);

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(ApiLog row);

    /**
     * 値が設定された列だけを指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insertSelective(ApiLog row);

    /**
     * 条件に合う行を指定範囲で取得する。
     *
     * @param example
     *     対象行の条件
     * @param rowBounds
     *     開始位置と取得件数
     * @return 指定範囲の検索結果
     */
    List<ApiLog> selectByExampleWithRowbounds(ApiLogExample example, RowBounds rowBounds);

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<ApiLog> selectByExample(ApiLogExample example);

    /**
     * 主キーで一件取得する。
     *
     * @param key
     *     対象行の主キー
     * @return 該当する行。存在しない場合はnull
     */
    ApiLog selectByPrimaryKey(ApiLogKey key);

    /**
     * 条件に合う行のうち指定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @param example
     *     対象行の条件
     * @return 更新件数
     */
    int updateByExampleSelective(@Param("row") ApiLog row,
            @Param("example") ApiLogExample example);

    /**
     * 条件に合う行を全列更新する。
     *
     * @param row
     *     更新後の値
     * @param example
     *     対象行の条件
     * @return 更新件数
     */
    int updateByExample(@Param("row") ApiLog row,
            @Param("example") ApiLogExample example);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(ApiLog row);

    /**
     * 主キーで指定した行の主キー以外の列を更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKey(ApiLog row);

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
}
