package jp.co.ha.db.mapper;

import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodPublication;

import org.apache.ibatis.annotations.Param;

/**
 * 本表の公開先と処理権を一行で管理する。
 *
 * @version 1.0.0
 */
public interface FoodPublicationMapper {

    /**
     * 取込の競合判定・切替のため本表の管理行をロックする。
     *
     * @return 最新の管理情報
     */
    FoodPublication lock();

    /**
     * 空いている処理権を取得する。
     *
     * @param importId
     *     取込ID
     * @return 更新件数
     */
    int claim(@Param("importId") Long importId);

    /**
     * 失敗した試行自身が保有する処理権だけを返す。
     *
     * @param importId
     *     取込ID
     * @return 更新件数
     */
    int release(@Param("importId") Long importId);

    /**
     * 開始世代と処理権を照合し、公開先・最大改訂順・世代を同時に更新する。
     *
     * @param version
     *     検証した公開対象版
     * @return 更新件数
     */
    int publish(FoodVersionInfo version);
}
