package jp.co.ha.business.food.service;

import java.util.Optional;

import jp.co.ha.business.food.dto.FoodDetail;

/**
 * 新規選択で使う現在の公開版と、履歴に保存した版の照会を区別する。
 *
 * @version 1.0.0
 */
public interface FoodReferenceService {

    /**
     * 現在の公開版で食品を照会する。
     *
     * @param foodNo
     *     食品番号
     * @return 未公開・未収録なら空
     */
    Optional<FoodDetail> findCurrent(String foodNo);

    /**
     * 以前の公開版を含め、指定した成功版に固定して照会する。
     *
     * @param versionId
     *     保存版ID
     * @param foodNo
     *     食品番号
     * @return 公開実績なし・未収録なら空
     */
    Optional<FoodDetail> findAtVersion(long versionId, String foodNo);
}
