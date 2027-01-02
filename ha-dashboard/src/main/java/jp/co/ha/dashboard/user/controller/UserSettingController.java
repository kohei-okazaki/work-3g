package jp.co.ha.dashboard.user.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.DASHBOARD_USER_SETTING_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.DASHBOARD_USER_SETTING_INPUT;
import static jp.co.ha.dashboard.view.DashboardView.LOGIN;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.DashboardSession;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.user.form.UserSettingForm;
import jp.co.ha.dashboard.user.service.UserSettingService;
import jp.co.ha.dashboard.view.BodyCompositionErrors;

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
    /** ログアウト時にCookieを破棄するリクエスト単位のレスポンス */
    private final HttpServletResponse response;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userSettingService
     *     利用者の登録・設定
     * @param sessionComponent
     *     確定前の入力を保持するセッション
     * @param response
     *     処理中のレスポンス
     */
    UserSettingController(UserSettingService userSettingService,
            SessionComponent sessionComponent, HttpServletResponse response) {
        this.response = response;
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

        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);

        return userSettingService.load(seqUserId, model);
    }

    @Override
    @GetMapping("/input")
    public String input(Model model, HttpServletRequest request) throws BaseException {
        if (request.getSession(false) != null) {
            sessionComponent.removeValue(request.getSession(false), SESSION_KEY_FORM);
        }
        return getView(model, DASHBOARD_USER_SETTING_INPUT);
    }

    @Override
    @MultiSubmitToken(DASHBOARD_USER_SETTING_CONFIRM)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid UserSettingForm form,
            BindingResult result, HttpServletRequest request) throws BaseException {

        sessionComponent.removeValue(request.getSession(), SESSION_KEY_FORM);
        if (result.hasErrors()) {
            BodyCompositionErrors.associate(result, new BodyComposition(form.getGoalBodyFatPercentage(),
                    form.getGoalMuscleMass(), form.getGoalWaistCircumference()), form.getGoalWeight(), true);
            return getView(model, DASHBOARD_USER_SETTING_INPUT);
        }

        var prepared = userSettingService.prepare(DashboardAuthInfo.requireSeqUserId(request), form);
        form.setCurrentPassword(null);
        form.setPassword(null);
        if (prepared.isEmpty()) {
            result.rejectValue("currentPassword", "invalid", "現在のパスワードを確認してください");
            return getView(model, DASHBOARD_USER_SETTING_INPUT);
        }
        sessionComponent.setValue(request.getSession(), SESSION_KEY_FORM, prepared.get());

        return getView(model, DASHBOARD_USER_SETTING_CONFIRM);
    }

    @Override
    @MultiSubmitToken(value = DASHBOARD_USER_SETTING_CONFIRM, check = true)
    @PostMapping("/complete")
    public String complete(Model model, UserSettingForm form,
            HttpServletRequest request) throws BaseException {

        DashboardUserDto prepared = sessionComponent
                .getValue(request.getSession(), SESSION_KEY_FORM, DashboardUserDto.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        sessionComponent.removeValue(request.getSession(), SESSION_KEY_FORM);
        boolean withdrawn = userSettingService.update(DashboardAuthInfo.requireSeqUserId(request), prepared);

        DashboardSession.logout(request, response);
        return redirectView(LOGIN) + (withdrawn ? "" : "?updated=true");
    }

    /**
     * 画面で入力する項目だけをバインド対象にする。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("userSettingForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("currentPassword", "password", "deleteFlag", "remarks",
                "mailAddress", "genderType", "birthDate",
                "goalWeight", "goalBodyFatPercentage", "goalMuscleMass", "goalWaistCircumference",
                "headerFlag", "footerFlag",
                "maskFlag", "enclosureCharFlag");
    }
}
