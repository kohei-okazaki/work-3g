package jp.co.ha.db.mapper;

import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodVersion;

import org.apache.ibatis.annotations.Param;

/**
 * 試行と版の紐付け、公開状態の遷移、公開済みの出典照会を担う。
 *
 * @version 1.0.0
 */
public interface FoodVersionMapper {

    /**
     * 未公開版を採番し、処理権を取得した世代を固定する。
     *
     * @param version
     *     採番前の版情報
     * @param generation
     *     公開世代
     * @return 登録件数
     */
    int insert(@Param("version") FoodVersion version, @Param("generation") long generation);

    /**
     * 該当試行が作成した未公開版を取得する。
     *
     * @param importId
     *     取込ID
     * @return 未公開版。該当しない場合は null
     */
    FoodVersionInfo findStaging(@Param("importId") Long importId);

    /**
     * 通常照会では公開先を、履歴照会では保存した成功版を取得する。
     *
     * @param versionId
     *     履歴の版ID。通常照会は未指定
     * @return 公開済みの版。該当しない場合は null
     */
    FoodVersionInfo findReleased(@Param("versionId") Long versionId);

    /**
     * 直前の公開版を過去版へ移す。
     *
     * @param versionId
     *     成分表版ID
     * @return 更新件数
     */
    int archive(@Param("versionId") Long versionId);

    /**
     * 検証した未公開版に公開日時を記録する。
     *
     * @param versionId
     *     成分表版ID
     * @param importId
     *     取込ID
     * @return 更新件数
     */
    int publish(@Param("versionId") Long versionId, @Param("importId") Long importId);

    /**
     * 該当試行の未公開版のみ失敗にする。
     *
     * @param importId
     *     取込ID
     * @return 更新件数
     */
    int fail(@Param("importId") Long importId);
}
