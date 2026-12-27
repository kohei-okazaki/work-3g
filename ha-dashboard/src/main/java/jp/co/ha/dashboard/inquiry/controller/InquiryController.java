package jp.co.ha.dashboard.inquiry.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.INQUIRY_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.INQUIRY_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.INQUIRY_INPUT;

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
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.inquiry.form.InquiryForm;
import jp.co.ha.dashboard.inquiry.service.InquiryService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;

/**
 * 健康管理_問い合わせ画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("inquiry")
public class InquiryController implements BaseWizardController<InquiryForm> {

    /** セッションキー：form */
    private static final String SESSION_KEY_FORM = "inquiryForm";

    /** 確定前の入力を保持するセッション */
    private final SessionComponent sessionComponent;
    /** 問い合わせフォームの処理 */
    private final InquiryService inquiryService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param sessionComponent
     *     確定前の入力を保持するセッション
     * @param inquiryService
     *     問い合わせフォームの処理
     */
    InquiryController(SessionComponent sessionComponent,
            InquiryService inquiryService) {
        this.sessionComponent = sessionComponent;
        this.inquiryService = inquiryService;
    }

    /**
     * Formを返す
     *
     * @param request
     *     フォームの初期化が行われる HTTP リクエスト
     * @return 問い合わせForm
     */
    @ModelAttribute("inquiryForm")
    public InquiryForm setUpForm(HttpServletRequest request) {
        InquiryForm form = new InquiryForm();
        return form;
    }

    @Override
    @GetMapping("/input")
    public String input(Model model, HttpServletRequest request) throws BaseException {

        // 問い合わせ種別リストを取得
        // TODO キャッシュ化すること
        model.addAttribute("typeList", inquiryService.getInquiryTypeMtList());

        return getView(model, INQUIRY_INPUT);
    }

    /**
     * {@inheritDoc}<br>
     * 検証エラー時は選択肢を再取得し、入力したカテゴリーを保ったまま再表示する。
     */
    @Override
    @MultiSubmitToken(INQUIRY_CONFIRM)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid InquiryForm form, BindingResult result,
            HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            return input(model, request);
        }

        // 入力時のカテゴリー名を表示し、登録用のコードはフォームに残す。
        String typeName = inquiryService.typeName(form);
        model.addAttribute("typeName", typeName);
        sessionComponent.setValue(request.getSession(), SESSION_KEY_FORM, form);

        return getView(model, INQUIRY_CONFIRM);
    }

    @Override
    @MultiSubmitToken(value = INQUIRY_CONFIRM, check = true)
    @PostMapping("/complete")
    public String complete(Model model, InquiryForm form, HttpServletRequest request)
            throws BaseException {

        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);

        // セッションから問い合わせForm情報を取得
        InquiryForm inquiryForm = sessionComponent
                .getValue(request.getSession(), SESSION_KEY_FORM, InquiryForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        // 問い合わせ管理情報を登録する
        inquiryService.register(seqUserId, inquiryForm);
        sessionComponent.removeValue(request.getSession(), SESSION_KEY_FORM);

        return getView(model, INQUIRY_COMPLETE);
    }

    /**
     * 画面で入力する項目だけをバインド対象にする。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("inquiryForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("title", "type", "body");
    }
}
