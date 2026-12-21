package jp.co.ha.dashboard.user.service.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.dto.PendingDashboardUserRegistration;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.service.DashboardUserRegistrationService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.user.form.UserRegistForm;
import jp.co.ha.dashboard.user.service.UserRegistService;

/**
 * 利用者登録フォームの確認と登録内容の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class UserRegistServiceImpl implements UserRegistService {

    /** 利用者の照会と登録 */
    private final DashboardUserRegistrationService dashboardUserRegistrationService;

    /**
     * 利用者の照会と登録を行う業務サービスを受け取る。
     *
     * @param dashboardUserRegistrationService
     *     利用者の照会と登録
     */
    public UserRegistServiceImpl(DashboardUserRegistrationService dashboardUserRegistrationService) {
        this.dashboardUserRegistrationService = dashboardUserRegistrationService;
    }

    @Override
    public Optional<PendingDashboardUserRegistration> prepare(UserRegistForm regForm, String source) {
        DashboardUserDto dto = new DashboardUserDto();
        dto.setMailAddress(regForm.getMailAddress());
        dto.setRemarks(regForm.getRemarks());
        dto.setGenderType(regForm.getGenderType());
        dto.setBirthDate(regForm.getBirthDate());
        dto.setGoalWeight(regForm.getGoalWeight());

        return dashboardUserRegistrationService.issue(dto, regForm.getPassword(), source);
    }

    @Override
    public boolean register(PendingDashboardUserRegistration pending, String code) throws BaseException {
        return dashboardUserRegistrationService.complete(pending, code);
    }
}
