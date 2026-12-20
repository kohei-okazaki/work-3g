package jp.co.ha.business.db.crud;

import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康情報の出力設定の書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface HealthInfoFileSettingWriteService {

    /**
     * 健康情報ファイル設定を登録する
     *
     * @param entity
     *     健康情報ファイル設定
     */
    void create(HealthInfoFileSetting entity);

    /**
     * 指定した健康情報ファイル設定を更新する
     *
     * @param entity
     *     健康情報ファイル設定
     */
    void update(HealthInfoFileSetting entity);
}
