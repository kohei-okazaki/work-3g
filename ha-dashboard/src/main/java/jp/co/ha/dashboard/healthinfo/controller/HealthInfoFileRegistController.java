package jp.co.ha.dashboard.healthinfo.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_FILE_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_FILE_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_FILE_INPUT;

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
import jp.co.ha.business.healthinfo.validator.HealthSubmissionValidator.RowOwnerMismatchException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoFileForm;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoFileRegistService;
import jp.co.ha.dashboard.healthinfo.validate.HealthInfoFileInputValidator;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;

/**
 * 健康情報一括登録画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("healthinfofile")
public class HealthInfoFileRegistController
        implements BaseWizardController<HealthInfoFileForm> {

    /** 健康情報のCSV の確認と一括登録 */
    private final HealthInfoFileRegistService healthInfoFileRegistService;
    /** 確認済みの入力情報を保持するセッション */
    private final SessionComponent sessionComponent;

    /**
     * 画面処理に必要な依存関係を受け取る。
     *
     * @param healthInfoFileRegistService
     *     健康情報のCSV の確認と一括登録
     * @param sessionComponent
     *     確認済みの入力情報を保持するセッション
     */
    HealthInfoFileRegistController(HealthInfoFileRegistService healthInfoFileRegistService,
            SessionComponent sessionComponent) {
        this.healthInfoFileRegistService = healthInfoFileRegistService;
        this.sessionComponent = sessionComponent;
    }

    /**
     * フォームを返す
     *
     * @return 健康情報ファイル入力画面フォーム
     */
    @ModelAttribute("healthInfoFileForm")
    public HealthInfoFileForm setUpForm() {
        return new HealthInfoFileForm();
    }

    /**
     * 入力を許可する項目と検証処理を設定する。
     *
     * @param binder
     *     入力フォームに専用のバリデーターを登録するデータバインダー
     */
    @InitBinder("healthInfoFileForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("multipartFile");
        binder.addValidators(new HealthInfoFileInputValidator());
    }

    @Override
    @GetMapping("/input")
    public String input(Model model, HttpServletRequest request) throws BaseException {
        return getView(model, HEALTH_INFO_FILE_INPUT);
    }

    @Override
    @MultiSubmitToken(HEALTH_INFO_FILE_CONFIRM)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid HealthInfoFileForm form,
            BindingResult result, HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            // validationエラーの場合
            return getView(model, HEALTH_INFO_FILE_INPUT);
        }

        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);

        String fileName;
        try {
            fileName = healthInfoFileRegistService.confirm(form.getMultipartFile(), seqUserId, model);
        } catch (RowOwnerMismatchException e) {
            // 入力画面を再表示しても多重送信トークンが発行されるため、以前の確認分を確定対象から外す。
            var session = request.getSession(false);
            if (session != null) {
                sessionComponent.removeValue(session, healthInfoFileRegistService.sessionKey(seqUserId));
            }
            result.rejectValue("multipartFile", "validate.message.CsvSeqUserIdMismatch",
                    new Object[] { e.getLine() }, null);
            return getView(model, HEALTH_INFO_FILE_INPUT);
        }

        // アップロードファイル名を設定
        sessionComponent.setValue(request.getSession(), healthInfoFileRegistService.sessionKey(seqUserId),
                fileName);

        return getView(model, HEALTH_INFO_FILE_CONFIRM);
    }

    @Override
    @MultiSubmitToken(value = HEALTH_INFO_FILE_CONFIRM, check = true)
    @PostMapping("/complete")
    public String complete(Model model, HealthInfoFileForm form,
            HttpServletRequest request) throws BaseException {

        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);

        String fileName = sessionComponent
                .getValue(request.getSession(), healthInfoFileRegistService.sessionKey(seqUserId),
                        String.class)
                .orElseThrow(() -> new BusinessException(
                        ILLEGAL_ACCESS_ERROR, "リクエスト情報が不正です セッションキー"
                                + healthInfoFileRegistService.sessionKey(seqUserId) + "が存在しない"));

        var result = healthInfoFileRegistService.complete(seqUserId, fileName);
        if (result.allSucceeded()) {
            sessionComponent.removeValue(request.getSession(),
                    healthInfoFileRegistService.sessionKey(seqUserId));
            healthInfoFileRegistService.remove(seqUserId, fileName);
        }

        model.addAttribute("registrationResult", result);
        return getView(model, HEALTH_INFO_FILE_COMPLETE);
    }
}
