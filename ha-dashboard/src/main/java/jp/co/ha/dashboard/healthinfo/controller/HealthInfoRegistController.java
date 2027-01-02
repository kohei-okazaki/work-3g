package jp.co.ha.dashboard.healthinfo.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_INPUT;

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
import org.springframework.web.servlet.ModelAndView;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoRegistService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.view.BodyCompositionErrors;

/**
 * 健康管理_健康情報登録画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("healthinfo")
public class HealthInfoRegistController implements BaseWizardController<HealthInfoForm> {

    /** 健康情報の登録と登録結果の出力 */
    private final HealthInfoRegistService healthInfoRegistService;
    /** 確認済みの入力情報を保持するセッション */
    private final SessionComponent sessionComponent;

    /**
     * 画面処理に必要な依存関係を受け取る。
     *
     * @param healthInfoRegistService
     *     健康情報の登録と登録結果の出力
     * @param sessionComponent
     *     確認済みの入力情報を保持するセッション
     */
    HealthInfoRegistController(HealthInfoRegistService healthInfoRegistService,
            SessionComponent sessionComponent) {
        this.healthInfoRegistService = healthInfoRegistService;
        this.sessionComponent = sessionComponent;
    }

    /**
     * Formを返す
     *
     * @return 身長と体重の登録に使用する空の入力フォーム
     */
    @ModelAttribute("healthInfoForm")
    public HealthInfoForm setUpForm() {
        return new HealthInfoForm();
    }

    @Override
    @GetMapping("/input")
    public String input(Model model, HttpServletRequest request) throws BaseException {
        return getView(model, HEALTH_INFO_INPUT);
    }

    @Override
    @MultiSubmitToken(HEALTH_INFO_CONFIRM)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid HealthInfoForm form, BindingResult result,
            HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            BodyCompositionErrors.associate(result, new BodyComposition(form.getBodyFatPercentage(),
                    form.getMuscleMass(), form.getWaistCircumference()), form.getWeight(), false);
            return getView(model, HEALTH_INFO_INPUT);
        }

        // sessionに健康情報Form情報を保持
        sessionComponent.setValue(request.getSession(), "healthInfoForm", form);

        return getView(model, HEALTH_INFO_CONFIRM);
    }

    @Override
    @MultiSubmitToken(value = HEALTH_INFO_CONFIRM, check = true)
    @PostMapping("/complete")
    public String complete(Model model, HealthInfoForm form, HttpServletRequest request)
            throws BaseException {

        // sessionより健康情報Form情報を取得
        HealthInfoForm healthInfoForm = sessionComponent
                .getValue(request.getSession(), "healthInfoForm", HealthInfoForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        healthInfoRegistService.complete(healthInfoForm, DashboardAuthInfo.requireSeqUserId(request), model);

        // CSVダウンロード時の健康情報IDの取得のため改めてsessionに設定
        sessionComponent.setValue(request.getSession(), "healthInfoForm",
                healthInfoForm);

        return getView(model, HEALTH_INFO_COMPLETE);
    }

    /**
     * 健康情報Excelをダウンロードする
     *
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @return 登録した健康情報を Excel ファイルとして返すビュー
     * @throws BaseException
     *     確認済みの健康情報を取得できない場合、または Excel の生成に失敗した場合
     * @throws BusinessException
     *     セッションに登録フォームがないか、対応する健康情報が見つからない場合
     */
    @GetMapping("/exceldownload")
    public ModelAndView excelDownload(HttpServletRequest request) throws BaseException {

        // 本人の登録結果を取得
        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);
        HealthInfoForm healthInfoForm = sessionComponent
                .getValue(request.getSession(), "healthInfoForm", HealthInfoForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        return new ModelAndView(healthInfoRegistService.excelDownload(
                healthInfoForm.getSeqHealthInfoId(), seqUserId));
    }

    /**
     * 健康情報CSVをダウンロードする
     *
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @param response
     *     CSV の内容とダウンロード用のヘッダーを書き込む HTTP レスポンス
     * @throws BaseException
     *     確認済みの健康情報を取得できない場合、または CSV の生成に失敗した場合
     * @throws BusinessException
     *     セッションに登録フォームがないか、対応する健康情報が見つからない場合
     * @throws SystemException
     *     CSV を HTTP レスポンスに出力できない場合
     */
    @GetMapping("/csvdownload")
    public void csvDownload(HttpServletRequest request, HttpServletResponse response)
            throws BaseException {

        // 本人の登録結果を取得
        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);
        HealthInfoForm healthInfoForm = sessionComponent
                .getValue(request.getSession(), "healthInfoForm", HealthInfoForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        healthInfoRegistService.csvDownload(healthInfoForm.getSeqHealthInfoId(), seqUserId, response);
    }

    /**
     * 画面で入力する項目だけをバインド対象にする。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("healthInfoForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("height", "weight", "bodyFatPercentage", "muscleMass", "waistCircumference");
    }
}
