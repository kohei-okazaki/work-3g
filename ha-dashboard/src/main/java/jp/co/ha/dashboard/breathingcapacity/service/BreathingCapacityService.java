package jp.co.ha.dashboard.breathingcapacity.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityParam;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityResult;
import jp.co.ha.business.breathingcapacity.service.BreathingCapacityCalculationService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.breathingcapacity.form.BreathingCapacityForm;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 肺活量計算の入力・結果変換。
 *
 * @version 1.0.0
 */
@Service
public class BreathingCapacityService {

    /** 肺活量計算 */
    private final BreathingCapacityCalculationService breathingCapacityCalculationService;
    /** 利用者情報の検索と変更 */
    private final DashboardUserService dashboardUserService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param breathingCapacityCalculationService
     *     肺活量計算
     * @param dashboardUserService
     *     利用者情報の検索と変更
     */
    public BreathingCapacityService(BreathingCapacityCalculationService breathingCapacityCalculationService,
            DashboardUserService dashboardUserService) {
        this.breathingCapacityCalculationService = breathingCapacityCalculationService;
        this.dashboardUserService = dashboardUserService;
    }

    /**
     * 利用者の年齢と性別で初期化する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 計算フォーム
     * @throws BusinessException
     *     利用者情報を取得できない場合
     */
    public BreathingCapacityForm initial(Long seqUserId) throws BusinessException {
        BreathingCapacityForm form = new BreathingCapacityForm();

        Optional<DashboardUserInfo> user = dashboardUserService.findById(seqUserId);

        form.setAge(dashboardUserService.getAge(user.get().getBirthDate()));
        form.setGender(user.get().getGenderType().toString());

        return form;
    }

    /**
     * ログイン利用者の登録情報を補って計算する。
     *
     * @param seqUserId
     *     ユーザID
     * @param form
     *     計算条件
     * @return 計算結果
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public BreathingCapacityResult calculate(Long seqUserId, BreathingCapacityForm form) throws BaseException {
        Optional<DashboardUserInfo> user = dashboardUserService.findById(seqUserId);

        BreathingCapacityParam param = new BreathingCapacityParam(form.getAge(),
                GenderType.of(user.get().getGenderType().intValue()), form.getHeight());

        return breathingCapacityCalculationService.calc(param);

    }
}
