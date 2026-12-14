package jp.co.ha.dashboard.user.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_REGIST_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_REGIST_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_REGIST_INPUT;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.component.annotation.MultiSubmitToken;
import jp.co.ha.business.component.annotation.NonAuth;
import jp.co.ha.business.dto.UserDto;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.user.form.UserRegistForm;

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

    /** メールアドレスの重複を確認し、利用者の新規登録を行うコンポーネント */
    private final UserComponent userComponent;
    /** 入力確認から登録完了まで利用者の登録フォームを保持するコンポーネント */
    private final SessionComponent sessionComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userComponent
     *     メールアドレスの重複を確認し、利用者の新規登録を行うコンポーネント
     * @param sessionComponent
     *     入力確認から登録完了まで利用者の登録フォームを保持するコンポーネント
     */
    UserRegistController(UserComponent userComponent, SessionComponent sessionComponent) {
        this.userComponent = userComponent;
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
        return getView(model, ACCOUNT_REGIST_INPUT);
    }

    @Override
    @NonAuth
    @MultiSubmitToken(factory = true)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid UserRegistForm form,
            BindingResult result, HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            return getView(model, ACCOUNT_REGIST_INPUT);
        }

        if (userComponent.isExistByMailAddress(form.getMailAddress())) {
            model.addAttribute("errorMessage", "指定されたメールアドレスは既に登録されています");
            return getView(model, ACCOUNT_REGIST_INPUT);
        }

        // sessionにユーザ登録Form情報を保持
        sessionComponent.setValue(request.getSession(), SESSION_KEY_FORM, form);

        return getView(model, ACCOUNT_REGIST_CONFIRM);
    }

    @Override
    @NonAuth
    @MultiSubmitToken(check = true)
    @PostMapping("/complete")
    public String complete(Model model, UserRegistForm form,
            HttpServletRequest request) throws BaseException {

        // sessionよりユーザ登録Form情報を取得
        UserRegistForm regForm = sessionComponent
                .getValue(request.getSession(), SESSION_KEY_FORM, UserRegistForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        UserDto dto = new UserDto();
        dto.setMailAddress(regForm.getMailAddress());
        dto.setPassword(regForm.getPassword());
        dto.setRemarks(regForm.getRemarks());
        dto.setGenderType(regForm.getGenderType());
        dto.setBirthDate(regForm.getBirthDate());
        dto.setGoalWeight(regForm.getGoalWeight());

        // 登録処理を行う
        userComponent.executeRegistUser(dto);

        sessionComponent.removeValue(request.getSession(), SESSION_KEY_FORM);

        return getView(model, ACCOUNT_REGIST_COMPLETE);
    }

    /**
     * 画面で入力する項目だけをバインド対象にする。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("userRegistForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("mailAddress", "password", "confirmPassword",
                "genderType", "birthDate", "goalWeight",
                "remarks");
    }
}
