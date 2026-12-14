package jp.co.ha.dashboard.user.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_SETTING_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_SETTING_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_SETTING_INPUT;
import static jp.co.ha.dashboard.view.DashboardView.LOGIN;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.component.annotation.MultiSubmitToken;
import jp.co.ha.business.dto.UserDto;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthInfo.type.GenderType;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.login.auth.DashboardAuthInfo;
import jp.co.ha.dashboard.user.form.UserSettingForm;
import jp.co.ha.db.entity.custom.CompositeUser;

/**
 * 健康管理_ユーザ設定コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("accountsetting")
public class UserSettingController implements BaseWizardController<UserSettingForm> {

    /** セッションキー：フォーム */
    private static final String SESSION_KEY_FORM = "userSettingForm";

    /** ログイン中の利用者の設定を取得し、変更を保存するコンポーネント */
    private final UserComponent userComponent;
    /** 確認済みの設定フォームをセッションで管理するコンポーネント */
    private final SessionComponent sessionComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userComponent
     *     ログイン中の利用者の設定を取得し、変更を保存するコンポーネント
     * @param sessionComponent
     *     確認済みの設定フォームをセッションで管理するコンポーネント
     */
    UserSettingController(UserComponent userComponent,
            SessionComponent sessionComponent) {
        this.userComponent = userComponent;
        this.sessionComponent = sessionComponent;
    }

    /**
     * 本人の設定を初期化する。
     *
     * @param request
     *     リクエスト情報
     * @param model
     *     表示専用情報の格納先
     * @return 本人の設定フォーム
     */
    @ModelAttribute("userSettingForm")
    public UserSettingForm setUpForm(HttpServletRequest request, Model model) {

        Long seqUserId = DashboardAuthInfo.requireUserId(request);

        CompositeUser user = userComponent.getUserBySeqUserId(seqUserId)
                .orElseThrow(() -> new AccessDeniedException("設定を取得できません"));
        model.addAttribute("passwordExpire", user.getPasswordExpire());
        return getForm(user);
    }

    @Override
    @GetMapping("/input")
    public String input(Model model, HttpServletRequest request) throws BaseException {
        return getView(model, ACCOUNT_SETTING_INPUT);
    }

    @Override
    @MultiSubmitToken(factory = true)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid UserSettingForm form,
            BindingResult result, HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            return getView(model, ACCOUNT_SETTING_INPUT);
        }

        // sessionにユーザ設定form情報を保持
        sessionComponent.setValue(request.getSession(), SESSION_KEY_FORM, form);

        return getView(model, ACCOUNT_SETTING_CONFIRM);
    }

    @Override
    @MultiSubmitToken(check = true)
    @PostMapping("/complete")
    public String complete(Model model, UserSettingForm form,
            HttpServletRequest request) throws BaseException {

        // sessionよりユーザ設定form情報を取得
        UserSettingForm userSettingForm = sessionComponent
                .getValue(request.getSession(), SESSION_KEY_FORM, UserSettingForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        UserDto dto = new UserDto();
        dto.setSeqUserId(DashboardAuthInfo.requireUserId(request));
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

        sessionComponent.removeValue(request.getSession(), SESSION_KEY_FORM);

        if (CommonFlag.of(userSettingForm.getDeleteFlag()).get()) {
            // ユーザ削除時はセッションを削除してログイン画面へ遷移
            SecurityContextHolder.clearContext();
            request.getSession().invalidate();
            return redirectView(LOGIN);
        }

        return getView(model, ACCOUNT_SETTING_COMPLETE);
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

    /**
     * 画面で入力する項目だけをバインド対象にする。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("userSettingForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("password", "deleteFlag", "remarks",
                "mailAddress", "genderType", "birthDate",
                "goalWeight", "headerFlag", "footerFlag",
                "maskFlag", "enclosureCharFlag");
    }
}
