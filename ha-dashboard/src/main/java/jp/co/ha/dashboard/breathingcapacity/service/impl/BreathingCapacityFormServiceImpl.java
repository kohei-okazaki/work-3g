package jp.co.ha.dashboard.breathingcapacity.service.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityParam;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityResult;
import jp.co.ha.business.breathingcapacity.service.BreathingCapacityCalculationService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.breathingcapacity.form.BreathingCapacityForm;
import jp.co.ha.dashboard.breathingcapacity.service.BreathingCapacityFormService;
import jp.co.ha.db.entity.User;

/**
 * 肺活量計算の入力・結果変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class BreathingCapacityFormServiceImpl implements BreathingCapacityFormService {

    /** 肺活量計算 */
    private final BreathingCapacityCalculationService component;
    /** 利用者情報の検索と変更 */
    private final UserAccountService userComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param component
     *     肺活量計算
     * @param userComponent
     *     利用者情報の検索と変更
     */
    public BreathingCapacityFormServiceImpl(BreathingCapacityCalculationService component,
            UserAccountService userComponent) {
        this.component = component;
        this.userComponent = userComponent;
    }

    @Override
    public BreathingCapacityForm initial(Long seqUserId) throws BusinessException {
        BreathingCapacityForm form = new BreathingCapacityForm();

        Optional<User> user = userComponent.findById(seqUserId);

        form.setAge(userComponent.getAge(user.get().getBirthDate()));
        form.setGender(user.get().getGenderType().toString());

        return form;
    }

    @Override
    public BreathingCapacityResult calculate(Long seqUserId, BreathingCapacityForm form) throws BaseException {
        Optional<User> user = userComponent.findById(seqUserId);

        BreathingCapacityParam param = new BreathingCapacityParam(form.getAge(),
                GenderType.of(user.get().getGenderType().intValue()), form.getHeight());

        return component.calc(param);

    }
}
