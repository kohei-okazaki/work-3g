package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.session.RowBounds;

import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.NewsInfoExample;
import jp.co.ha.db.entity.NewsInfoKey;

/**
 * お知らせの検索と更新を行う。
 *
 * @version 1.0.0
 */
public interface NewsInfoMapper {

    /**
     * 条件に合う行を数える。
     *
     * @param example
     *     対象行の条件
     * @return 該当件数
     */
    long countByExample(NewsInfoExample example);

    /**
     * 条件に合う行を物理削除する。
     *
     * @param example
     *     対象行の条件
     * @return 削除件数
     */
    int deleteByExample(NewsInfoExample example);

    /**
     * 主キーで指定した行を物理削除する。
     *
     * @param key
     *     対象行の主キー
     * @return 削除件数
     */
    int deleteByPrimaryKey(NewsInfoKey key);

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(NewsInfo row);

    /**
     * 値が設定された列だけを指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insertSelective(NewsInfo row);

    /**
     * 条件に合う行を指定範囲で取得する。
     *
     * @param example
     *     対象行の条件
     * @param rowBounds
     *     開始位置と取得件数
     * @return 指定範囲の検索結果
     */
    List<NewsInfo> selectByExampleWithRowbounds(NewsInfoExample example,
            RowBounds rowBounds);

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<NewsInfo> selectByExample(NewsInfoExample example);

    /**
     * 主キーで一件取得する。
     *
     * @param key
     *     対象行の主キー
     * @return 該当する行。存在しない場合はnull
     */
    NewsInfo selectByPrimaryKey(NewsInfoKey key);

    /**
     * 条件に合う行のうち指定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @param example
     *     対象行の条件
     * @return 更新件数
     */
    int updateByExampleSelective(@Param("row") NewsInfo row,
            @Param("example") NewsInfoExample example);

    /**
     * 条件に合う行を全列更新する。
     *
     * @param row
     *     更新後の値
     * @param example
     *     対象行の条件
     * @return 更新件数
     */
    int updateByExample(@Param("row") NewsInfo row,
            @Param("example") NewsInfoExample example);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(NewsInfo row);

    /**
     * 主キーで指定した行の主キー以外の列を更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKey(NewsInfo row);
}
