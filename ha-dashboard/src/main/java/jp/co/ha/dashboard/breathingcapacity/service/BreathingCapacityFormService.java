package jp.co.ha.dashboard.breathingcapacity.service;

import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityResult;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.breathingcapacity.form.BreathingCapacityForm;

/**
 * 肺活量計算の入力・結果変換。
 *
 * @version 1.0.0
 */
public interface BreathingCapacityFormService {

    /**
     * 利用者の年齢と性別で初期化する。
     *
     * @param seqUserId
     *     利用者 ID
     * @return 計算フォーム
     * @throws BusinessException
     *     利用者情報を取得できない場合
     */
    BreathingCapacityForm initial(Long seqUserId) throws BusinessException;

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
    BreathingCapacityResult calculate(Long seqUserId, BreathingCapacityForm form) throws BaseException;
}
