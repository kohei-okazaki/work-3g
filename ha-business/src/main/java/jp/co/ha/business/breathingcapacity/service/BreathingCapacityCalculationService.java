package jp.co.ha.business.breathingcapacity.service;

import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityParam;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityResult;
import jp.co.ha.common.exception.BaseException;

/**
 * 肺活量の算出。
 *
 * @version 1.0.0
 */
public interface BreathingCapacityCalculationService {

    /**
     * 肺活量計算処理を行う
     *
     * @param param
     *     年齢、性別、身長の入力値
     * @return 入力条件、予測肺活量、肺活量の割合を含む結果
     * @throws BaseException
     *     肺活量計算APIの処理が成功以外
     */
    BreathingCapacityResult calc(BreathingCapacityParam param)
            throws BaseException;
}
