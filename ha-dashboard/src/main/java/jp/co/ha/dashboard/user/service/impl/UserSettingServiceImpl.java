package jp.co.ha.dashboard.user.service.impl;

import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.dashboard.user.form.UserSettingForm;
import jp.co.ha.dashboard.user.service.UserSettingService;
import jp.co.ha.db.dto.CompositeUser;

/**
 * 利用者設定フォームの初期表示と更新内容の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class UserSettingServiceImpl implements UserSettingService {

    /** 利用者の照会と更新 */
    private final DashboardUserService dashboardUserService;

    /**
     * 利用者の照会と更新を行う業務サービスを受け取る。
     *
     * @param dashboardUserService
     *     利用者の照会と更新
     */
    public UserSettingServiceImpl(DashboardUserService dashboardUserService) {
        this.dashboardUserService = dashboardUserService;
    }

    @Override
    public Optional<DashboardUserDto> prepare(Long seqUserId, UserSettingForm userSettingForm) {
        var password = dashboardUserService.preparePasswordChange(seqUserId, userSettingForm.getCurrentPassword(),
                userSettingForm.getPassword());
        if (password.isEmpty()) {
            return Optional.empty();
        }
        DashboardUserDto dto = new DashboardUserDto();
        dto.setSeqUserId(seqUserId);
        dto.setPassword(password.get());
        dto.setRemarks(userSettingForm.getRemarks());
        dto.setMailAddress(userSettingForm.getMailAddress());
        dto.setGenderType(userSettingForm.getGenderType());
        dto.setBirthDate(userSettingForm.getBirthDate());
        dto.setGoalWeight(userSettingForm.getGoalWeight());
        dto.setGoalBodyFatPercentage(userSettingForm.getGoalBodyFatPercentage());
        dto.setGoalMuscleMass(userSettingForm.getGoalMuscleMass());
        dto.setGoalWaistCircumference(userSettingForm.getGoalWaistCircumference());
        dto.setDeleteFlag(CommonFlag.of(userSettingForm.getDeleteFlag()).get());
        dto.setHeaderFlag(CommonFlag.of(userSettingForm.getHeaderFlag()).get());
        dto.setFooterFlag(CommonFlag.of(userSettingForm.getFooterFlag()).get());
        dto.setMaskFlag(CommonFlag.of(userSettingForm.getMaskFlag()).get());
        dto.setEnclosureCharFlag(
                CommonFlag.of(userSettingForm.getEnclosureCharFlag()).get());

        return Optional.of(dto);
    }

    @Override
    public boolean update(Long seqUserId, DashboardUserDto dto) throws BaseException {
        if (!seqUserId.equals(dto.getSeqUserId())) {
            throw new AccessDeniedException("確認したアカウントと一致しません");
        }
        dashboardUserService.updateSettings(dto);
        return dto.getDeleteFlag();
    }

    @Override
    public UserSettingForm load(Long seqUserId, Model model) {
        CompositeUser user = dashboardUserService.findWithSettingsById(seqUserId)
                .orElseThrow(() -> new AccessDeniedException("設定を取得できません"));
        model.addAttribute("passwordExpire", user.getPasswordExpire());
        return getForm(user);
    }

    /**
     * 設定画面で編集できる項目だけを初期化する。
     *
     * @param user
     *     本人の現在の設定
     * @return パスワード未入力の設定フォーム
     */
    private UserSettingForm getForm(CompositeUser user) {
        UserSettingForm form = new UserSettingForm();
        form.setRemarks(user.getRemarks());
        form.setMailAddress(user.getMailAddress());
        form.setBirthDate(user.getBirthDate());
        form.setGoalWeight(user.getGoalWeight());
        form.setGoalBodyFatPercentage(user.getGoalBodyFatPercentage());
        form.setGoalMuscleMass(user.getGoalMuscleMass());
        form.setGoalWaistCircumference(user.getGoalWaistCircumference());
        form.setGenderType(GenderType.of(user.getGenderType()).getValue());
        form.setDeleteFlag(user.isDeleteFlag()
                ? CommonFlag.TRUE.getValue()
                : CommonFlag.FALSE.getValue());
        form.setHeaderFlag(user.isHeaderFlag()
                ? CommonFlag.TRUE.getValue()
                : CommonFlag.FALSE.getValue());
        form.setFooterFlag(user.isFooterFlag()
                ? CommonFlag.TRUE.getValue()
                : CommonFlag.FALSE.getValue());
        form.setMaskFlag(user.isMaskFlag()
                ? CommonFlag.TRUE.getValue()
                : CommonFlag.FALSE.getValue());
        form.setEnclosureCharFlag(user.isEnclosureCharFlag()
                ? CommonFlag.TRUE.getValue()
                : CommonFlag.FALSE.getValue());
        return form;
    }
}
