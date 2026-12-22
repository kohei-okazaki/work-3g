package jp.co.ha.dashboard.user.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.DASHBOARD_USER_REGIST_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.DASHBOARD_USER_REGIST_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.DASHBOARD_USER_REGIST_INPUT;

import jakarta.servlet.http.HttpServletRequest;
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

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.user.dto.PendingDashboardUserRegistration;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.security.NonAuth;
import jp.co.ha.dashboard.user.form.UserRegistForm;
import jp.co.ha.dashboard.user.service.UserRegistService;
import jp.co.ha.dashboard.user.validate.UserRegistValidator;

/**
 * 健康管理_ユーザ登録画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("accountregist")
public class UserRegistController implements BaseWizardController<UserRegistForm> {

    /** セッションキー：フォーム */
    private static final String SESSION_KEY_FORM = "userRegistForm";

    /** 利用者の登録・設定 */
    private final UserRegistService userRegistService;
    /** 確定前の入力を保持するセッション */
    private final SessionComponent sessionComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userRegistService
     *     利用者の登録・設定
     * @param sessionComponent
     *     確定前の入力を保持するセッション
     */
    UserRegistController(UserRegistService userRegistService,
            SessionComponent sessionComponent) {
        this.userRegistService = userRegistService;
        this.sessionComponent = sessionComponent;
    }

    /**
     * Formを返す
     *
     * @return 利用者の新規登録に使用する空の入力フォーム
     */
    @ModelAttribute("userRegistForm")
    public UserRegistForm setUpForm() {
        return new UserRegistForm();
    }

    @Override
    @NonAuth
    @GetMapping("/input")
    public String input(Model model, HttpServletRequest request) throws BaseException {
        if (request.getSession(false) != null) {
            sessionComponent.removeValue(request.getSession(false), SESSION_KEY_FORM);
        }
        return getView(model, DASHBOARD_USER_REGIST_INPUT);
    }

    @Override
    @NonAuth
    @MultiSubmitToken(DASHBOARD_USER_REGIST_CONFIRM)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid UserRegistForm form,
            BindingResult result, HttpServletRequest request) throws BaseException {

        // 再確認に失敗した後、前回の登録内容を確定できないようにする。
        var session = request.getSession(false);
        if (session != null) {
            sessionComponent.removeValue(session, SESSION_KEY_FORM);
        }

        if (result.hasErrors()) {
            return getView(model, DASHBOARD_USER_REGIST_INPUT);
        }

        var prepared = userRegistService.prepare(form, request.getRemoteAddr());
        form.setPassword(null);
        form.setConfirmPassword(null);
        if (prepared.isEmpty()) {
            model.addAttribute("errorMessage", "確認コードを送信できませんでした。時間をおいてお試しください。");
            return getView(model, DASHBOARD_USER_REGIST_INPUT);
        }
        sessionComponent.setValue(request.getSession(), SESSION_KEY_FORM, prepared.get());

        return getView(model, DASHBOARD_USER_REGIST_CONFIRM);
    }

    @Override
    @NonAuth
    @MultiSubmitToken(value = DASHBOARD_USER_REGIST_CONFIRM, check = true)
    @PostMapping("/complete")
    public String complete(Model model, UserRegistForm form,
            HttpServletRequest request) throws BaseException {

        PendingDashboardUserRegistration prepared = sessionComponent
                .getValue(request.getSession(), SESSION_KEY_FORM, PendingDashboardUserRegistration.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        sessionComponent.removeValue(request.getSession(), SESSION_KEY_FORM);
        String[] codes = request.getParameterValues("verificationCode");
        if (codes == null || codes.length != 1 || !userRegistService.register(prepared, codes[0])) {
            model.addAttribute("errorMessage", "確認コードが無効です。登録内容を再入力して、新しいコードを取得してください。");
            return getView(model, DASHBOARD_USER_REGIST_INPUT);
        }

        return getView(model, DASHBOARD_USER_REGIST_COMPLETE);
    }

    /**
     * 画面の入力項目にバインドを限定し、単項目チェック後にパスワードを照合する。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("userRegistForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("mailAddress", "password", "confirmPassword",
                "genderType", "birthDate", "goalWeight",
                "remarks");
        binder.addValidators(new UserRegistValidator());
    }
}
