package jp.co.ha.business.food.service;

import java.time.LocalDate;

import jp.co.ha.business.food.dto.FoodExport;

/**
 * 取込ごとの排他と公開済みマスタの抽出を担う。
 *
 * @version 1.0.0
 */
public interface FoodExportService {

    /**
     * 呼出元の取引が終わるまで当該取込に対する別の出力を待たせる。
     *
     * @param importId
     *     元の取込ID
     * @param publishedVersionId
     *     引き渡された版ID。再送時は未指定
     * @param targetDate
     *     引き渡された配置日。再送時は未指定
     * @return 履歴と照合済みの分析対象
     * @throws IllegalStateException
     *     公開実績がない場合、引数またはマスタの件数が一致しない場合
     */
    FoodExport load(long importId, Long publishedVersionId, LocalDate targetDate);
}
