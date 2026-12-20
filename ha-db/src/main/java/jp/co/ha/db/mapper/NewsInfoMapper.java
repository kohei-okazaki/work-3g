package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.entity.NewsInfo;

/**
 * お知らせの検索・件数取得・登録・更新・削除を行う。
 *
 * @version 1.0.0
 */
public interface NewsInfoMapper {

    /**
     * 主キーで指定した行を物理削除する。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return 削除件数
     */
    int deleteByPrimaryKey(@Param("seqNewsInfoId") Long seqNewsInfoId);

    /**
     * 全列を指定して登録し、DBが採番した主キーをrowのseqNewsInfoIdに書き戻す。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(NewsInfo row);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(NewsInfo row);

    /**
     * 未削除のお知らせを数える。IDがnullなら全件を対象とする。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return 該当件数
     */
    long countActive(@Param("seqNewsInfoId") Long seqNewsInfoId);

    /**
     * IDで未削除のお知らせを取得する。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return 検索結果。該当しない場合はnull
     */
    NewsInfo findActiveById(@Param("seqNewsInfoId") Long seqNewsInfoId);

    /**
     * 未削除のお知らせを取得する。
     *
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<NewsInfo> findActive(@Param("option") SelectOption option);
}
