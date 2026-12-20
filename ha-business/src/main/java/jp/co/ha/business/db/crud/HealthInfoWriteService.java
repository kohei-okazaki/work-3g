package jp.co.ha.business.db.crud;

import java.util.List;

import jp.co.ha.db.entity.HealthInfo;

/**
 * 健康情報の書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface HealthInfoWriteService {

    /**
     * 健康情報を登録する
     *
     * @param entity
     *     健康情報
     */
    void create(HealthInfo entity);

    /**
     * 健康情報リストを登録する
     *
     * @param entityList
     *     健康情報リスト
     */
    void create(List<HealthInfo> entityList);

    /**
     * 健康情報を更新する
     *
     * @param entity
     *     健康情報
     */
    void update(HealthInfo entity);
}
