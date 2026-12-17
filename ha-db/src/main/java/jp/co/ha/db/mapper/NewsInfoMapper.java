package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.NewsInfoExample;

/**
 * お知らせの検索・件数取得・登録・更新・削除を行う。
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
     * 主キーで指定した行を物理削除する。
     *
     * @param seqNewsInfoId
     *     対象行の主キー
     * @return 削除件数
     */
    int deleteByPrimaryKey(@Param("seqNewsInfoId") Long seqNewsInfoId);

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(NewsInfo row);

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<NewsInfo> selectByExample(NewsInfoExample example);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(NewsInfo row);
}
