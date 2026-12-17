package jp.co.ha.db.mapper;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康情報ファイル設定の検索・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface HealthInfoFileSettingMapper {

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(HealthInfoFileSetting row);

    /**
     * 主キーで一件取得する。
     *
     * @param seqUserId
     *     対象行の主キー
     * @return 該当する行。存在しない場合はnull
     */
    HealthInfoFileSetting selectByPrimaryKey(@Param("seqUserId") Long seqUserId);

    /**
     * 主キーで指定した行の主キー以外の列を更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKey(HealthInfoFileSetting row);
}
