package jp.co.ha.dashboard.user.service;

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
import jp.co.ha.db.dto.CompositeUser;

/**
 * 利用者設定フォームの初期表示と更新内容の変換。
 *
 * @version 1.0.0
 */
@Service
public class UserSettingService {

    /** 利用者の照会と更新 */
    private final DashboardUserService dashboardUserService;

    /**
     * 利用者の照会と更新を行う業務サービスを受け取る。
     *
     * @param dashboardUserService
     *     利用者の照会と更新
     */
    public UserSettingService(DashboardUserService dashboardUserService) {
        this.dashboardUserService = dashboardUserService;
    }

    /**
     * 本人確認を行い、設定の確定に必要な情報を作成する。
     *
     * @param seqUserId
     *     認証本人のID
     * @param userSettingForm
     *     変更内容
     * @return 本人確認に成功した場合の更新情報
     */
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

    /**
     * 設定フォームの入力値を更新する。
     *
     * @param seqUserId
     *     ユーザID
     * @param dto
     *     確認済みの設定情報
     * @return 退会した場合は true
     * @throws org.springframework.security.access.AccessDeniedException
     *     確認した本人と異なる場合
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public boolean update(Long seqUserId, DashboardUserDto dto) throws BaseException {
        if (!seqUserId.equals(dto.getSeqUserId())) {
            throw new AccessDeniedException("確認したアカウントと一致しません");
        }
        dashboardUserService.updateSettings(dto);
        return dto.getDeleteFlag();
    }

    /**
     * 設定画面の初期値を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param model
     *     有効期限の表示先
     * @return 初期フォーム
     */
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
