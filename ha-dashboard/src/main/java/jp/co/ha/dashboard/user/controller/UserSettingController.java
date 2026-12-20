package jp.co.ha.dashboard.user.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_SETTING_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_SETTING_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_SETTING_INPUT;
import static jp.co.ha.dashboard.view.DashboardView.LOGIN;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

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

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.user.form.UserSettingForm;
import jp.co.ha.dashboard.user.service.UserSettingService;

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

    /** 利用者の登録・設定 */
    private final UserSettingService userSettingService;
    /** 確定前の入力を保持するセッション */
    private final SessionComponent sessionComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userSettingService
     *     利用者の登録・設定
     * @param sessionComponent
     *     確定前の入力を保持するセッション
     */
    UserSettingController(UserSettingService userSettingService,
            SessionComponent sessionComponent) {
        this.userSettingService = userSettingService;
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

        return userSettingService.load(seqUserId, model);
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

        boolean withdrawn = userSettingService.update(DashboardAuthInfo.requireUserId(request), userSettingForm);
        sessionComponent.removeValue(request.getSession(), SESSION_KEY_FORM);

        if (withdrawn) {
            // ユーザ削除時はセッションを削除してログイン画面へ遷移
            SecurityContextHolder.clearContext();
            request.getSession().invalidate();
            return redirectView(LOGIN);
        }

        return getView(model, ACCOUNT_SETTING_COMPLETE);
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
