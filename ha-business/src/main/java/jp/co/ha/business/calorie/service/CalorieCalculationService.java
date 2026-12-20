package jp.co.ha.business.calorie.service;

import jp.co.ha.business.calorie.dto.CalorieCalcParam;
import jp.co.ha.business.calorie.dto.CalorieCalcResult;
import jp.co.ha.common.exception.BaseException;

/**
 * カロリーの算出。
 *
 * @version 1.0.0
 */
public interface CalorieCalculationService {

    /**
     * カロリー計算処理を行う
     *
     * @param param
     *     年齢、性別、身長、体重、生活活動代謝の入力値
     * @return 入力条件、基礎代謝、一日の消費カロリーを含む結果
     * @throws BaseException
     *     カロリー計算APIの処理が成功以外
     */
    CalorieCalcResult calc(CalorieCalcParam param)
            throws BaseException;
}
