package jp.co.ha.dashboard.user.service.impl;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.user.dto.UserDto;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.dashboard.user.form.UserRegistForm;
import jp.co.ha.dashboard.user.form.UserSettingForm;
import jp.co.ha.dashboard.user.service.UserFormService;
import jp.co.ha.db.dto.CompositeUser;

/**
 * 登録・設定フォームと利用者情報の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class UserFormServiceImpl implements UserFormService {

    /** 利用者情報の検索と変更 */
    private final UserAccountService userComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userComponent
     *     利用者情報の検索と変更
     */
    public UserFormServiceImpl(UserAccountService userComponent) {
        this.userComponent = userComponent;
    }

    @Override
    public boolean isExistByMailAddress(String address) {
        return userComponent.isExistByMailAddress(address);
    }

    @Override
    public void register(UserRegistForm regForm) throws BaseException {
        UserDto dto = new UserDto();
        dto.setMailAddress(regForm.getMailAddress());
        dto.setPassword(regForm.getPassword());
        dto.setRemarks(regForm.getRemarks());
        dto.setGenderType(regForm.getGenderType());
        dto.setBirthDate(regForm.getBirthDate());
        dto.setGoalWeight(regForm.getGoalWeight());

        // 登録処理を行う
        userComponent.executeRegistUser(dto);

    }

    @Override
    public boolean update(Long id, UserSettingForm userSettingForm) throws BaseException {
        UserDto dto = new UserDto();
        dto.setSeqUserId(id);
        dto.setPassword(userSettingForm.getPassword());
        dto.setRemarks(userSettingForm.getRemarks());
        dto.setMailAddress(userSettingForm.getMailAddress());
        dto.setGenderType(userSettingForm.getGenderType());
        dto.setBirthDate(userSettingForm.getBirthDate());
        dto.setGoalWeight(userSettingForm.getGoalWeight());
        dto.setDeleteFlag(CommonFlag.of(userSettingForm.getDeleteFlag()).get());
        dto.setHeaderFlag(CommonFlag.of(userSettingForm.getHeaderFlag()).get());
        dto.setFooterFlag(CommonFlag.of(userSettingForm.getFooterFlag()).get());
        dto.setMaskFlag(CommonFlag.of(userSettingForm.getMaskFlag()).get());
        dto.setEnclosureCharFlag(
                CommonFlag.of(userSettingForm.getEnclosureCharFlag()).get());

        // form情報から更新処理を行う
        userComponent.executeUpdateUser(dto);

        return CommonFlag.of(userSettingForm.getDeleteFlag()).get();
    }

    @Override
    public UserSettingForm load(Long id, Model model) {
        CompositeUser user = userComponent.getUserBySeqUserId(id)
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
