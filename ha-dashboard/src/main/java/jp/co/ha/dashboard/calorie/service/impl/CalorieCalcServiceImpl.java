package jp.co.ha.dashboard.calorie.service.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.calorie.dto.CalorieCalcParam;
import jp.co.ha.business.calorie.dto.CalorieCalcResult;
import jp.co.ha.business.calorie.service.CalorieCalculationService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;
import jp.co.ha.dashboard.calorie.service.CalorieCalcService;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * カロリー計算の入力・結果変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class CalorieCalcServiceImpl implements CalorieCalcService {

    /** カロリー計算 */
    private final CalorieCalculationService calorieCalculationService;
    /** 利用者情報の検索と変更 */
    private final DashboardUserAccountService dashboardUserAccountService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param calorieCalculationService
     *     カロリー計算
     * @param dashboardUserAccountService
     *     利用者情報の検索と変更
     */
    public CalorieCalcServiceImpl(CalorieCalculationService calorieCalculationService,
            DashboardUserAccountService dashboardUserAccountService) {
        this.calorieCalculationService = calorieCalculationService;
        this.dashboardUserAccountService = dashboardUserAccountService;
    }

    @Override
    public CalorieCalcForm initial(Long seqUserId) throws BusinessException {
        CalorieCalcForm form = new CalorieCalcForm();

        Optional<DashboardUserInfo> user = dashboardUserAccountService.findById(seqUserId);

        form.setAge(dashboardUserAccountService.getAge(user.get().getBirthDate()));
        form.setGender(user.get().getGenderType().toString());

        return form;
    }

    @Override
    public CalorieCalcResult calculate(Long seqUserId, CalorieCalcForm form) throws BaseException {
        Optional<DashboardUserInfo> user = dashboardUserAccountService.findById(seqUserId);

        CalorieCalcParam param = new CalorieCalcParam(form.getAge(),
                GenderType.of(user.get().getGenderType().intValue()), form.getHeight(),
                form.getWeight(), form.getLifeWorkMetabolism());

        return calorieCalculationService.calc(param);

    }
}
