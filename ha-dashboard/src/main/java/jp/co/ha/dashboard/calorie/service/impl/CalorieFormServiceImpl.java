package jp.co.ha.dashboard.calorie.service.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.calorie.dto.CalorieCalcParam;
import jp.co.ha.business.calorie.dto.CalorieCalcResult;
import jp.co.ha.business.calorie.service.CalorieCalculationService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;
import jp.co.ha.dashboard.calorie.service.CalorieFormService;
import jp.co.ha.db.entity.User;

/**
 * カロリー計算の入力・結果変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class CalorieFormServiceImpl implements CalorieFormService {

    /** カロリー計算 */
    private final CalorieCalculationService calorieCalcComponent;
    /** 利用者情報の検索と変更 */
    private final UserAccountService userComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param calorieCalcComponent
     *     カロリー計算
     * @param userComponent
     *     利用者情報の検索と変更
     */
    public CalorieFormServiceImpl(CalorieCalculationService calorieCalcComponent,
            UserAccountService userComponent) {
        this.calorieCalcComponent = calorieCalcComponent;
        this.userComponent = userComponent;
    }

    @Override
    public CalorieCalcForm initial(Long seqUserId) throws BusinessException {
        CalorieCalcForm form = new CalorieCalcForm();

        Optional<User> user = userComponent.findById(seqUserId);

        form.setAge(userComponent.getAge(user.get().getBirthDate()));
        form.setGender(user.get().getGenderType().toString());

        return form;
    }

    @Override
    public CalorieCalcResult calculate(Long seqUserId, CalorieCalcForm form) throws BaseException {
        Optional<User> user = userComponent.findById(seqUserId);

        CalorieCalcParam param = new CalorieCalcParam(form.getAge(),
                GenderType.of(user.get().getGenderType().intValue()), form.getHeight(),
                form.getWeight(), form.getLifeWorkMetabolism());

        return calorieCalcComponent.calc(param);

    }
}
