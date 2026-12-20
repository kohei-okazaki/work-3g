package jp.co.ha.dashboard.calorie.service;

import jp.co.ha.business.calorie.dto.CalorieCalcResult;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;

/**
 * カロリー計算の入力・結果変換。
 *
 * @version 1.0.0
 */
public interface CalorieFormService {

    /**
     * 利用者の年齢と性別で初期化する。
     *
     * @param seqUserId
     *     利用者 ID
     * @return 計算フォーム
     * @throws BusinessException
     *     利用者情報を取得できない場合
     */
    CalorieCalcForm initial(Long seqUserId) throws BusinessException;

    /**
     * ログイン利用者の登録情報を補って計算する。
     *
     * @param seqUserId
     *     利用者 ID
     * @param form
     *     計算条件
     * @return 計算結果
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    CalorieCalcResult calculate(Long seqUserId, CalorieCalcForm form) throws BaseException;
}
