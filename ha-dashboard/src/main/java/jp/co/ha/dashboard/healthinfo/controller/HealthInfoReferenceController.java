package jp.co.ha.dashboard.healthinfo.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_REFERNCE;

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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoReferenceForm;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoReferenceService;
import jp.co.ha.dashboard.healthinfo.validate.HealthInfoReferenceValidator;
import jp.co.ha.dashboard.security.DashboardAuthInfo;

/**
 * 健康管理_健康情報照会画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("healthinforeference")
public class HealthInfoReferenceController implements BaseWebController {

    /** 健康情報の照会と検索結果の出力 */
    private final HealthInfoReferenceService healthInfoReferenceService;
    /** 確認済みの入力情報を保持するセッション */
    private final SessionComponent sessionComponent;

    /**
     * 画面処理に必要な依存関係を受け取る。
     *
     * @param healthInfoReferenceService
     *     健康情報の照会と検索結果の出力
     * @param sessionComponent
     *     確認済みの入力情報を保持するセッション
     */
    HealthInfoReferenceController(HealthInfoReferenceService healthInfoReferenceService,
            SessionComponent sessionComponent) {
        this.healthInfoReferenceService = healthInfoReferenceService;
        this.sessionComponent = sessionComponent;
    }

    /**
     * 単日検索では終了日を日付変換の対象から外し、検索条件の検証を設定する。
     *
     * @param binder
     *     入力フォームに専用のバリデーターを登録するデータバインダー
     * @param request
     *     登録日の指定方法を取得する HTTP リクエスト
     */
    @InitBinder("healthInfoReferenceForm")
    public void initBinder(WebDataBinder binder, HttpServletRequest request) {
        if (CommonFlag.TRUE.is(request.getParameter("healthInfoRegDateSelectFlag"))) {
            binder.setAllowedFields("seqHealthInfoId", "healthInfoRegDateSelectFlag", "fromHealthInfoRegDate");
        } else {
            binder.setAllowedFields("seqHealthInfoId", "healthInfoRegDateSelectFlag", "fromHealthInfoRegDate",
                    "toHealthInfoRegDate");
        }
        binder.addValidators(new HealthInfoReferenceValidator());
    }

    /**
     * Formを返す
     *
     * @return 期間検索を選択した健康情報検索フォーム
     */
    @ModelAttribute("healthInfoReferenceForm")
    public HealthInfoReferenceForm setUpForm() {
        HealthInfoReferenceForm form = new HealthInfoReferenceForm();
        form.setHealthInfoRegDateSelectFlag(CommonFlag.FALSE.getValue());
        return form;
    }

    /**
     * 照会前画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @return 照会前画面
     */
    @GetMapping("/index")
    public String index(Model model) {
        model.addAttribute("isRefered", false);
        return getView(model, HEALTH_INFO_REFERNCE);
    }

    /**
     * 照会処理を行う
     *
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param form
     *     健康情報IDまたは健康情報作成日時の範囲を指定する検索フォーム
     * @param result
     *     入力フォームの検証結果
     * @param page
     *     ページ数
     * @return 照会後画面
     * @throws BaseException
     *     健康情報の検索結果または該当件数を取得できない場合
     */
    @GetMapping("/refer")
    public String refer(HttpServletRequest request, Model model,
            @Valid HealthInfoReferenceForm form, BindingResult result,
            @RequestParam(name = "page", defaultValue = "0", required = false) String page)
            throws BaseException {

        if (result.hasErrors()) {
            return getView(model, HEALTH_INFO_REFERNCE);
        }

        HealthInfoReferenceDto dto = healthInfoReferenceService.refer(form,
                DashboardAuthInfo.requireSeqUserId(request), page, model);
        sessionComponent.setValue(request.getSession(), "healthInfoReferenceDto", dto);

        return getView(model, HEALTH_INFO_REFERNCE);
    }

    /**
     * Excelダウンロードを実行
     *
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @return 照会結果を Excel ファイルとして返すビュー
     * @throws BaseException
     *     検索結果を取得できない場合、または Excel の生成に失敗した場合
     * @throws SystemException
     *     セッションに検索条件が保存されていない場合
     */
    @GetMapping("/exceldownload")
    public ModelAndView excelDownload(HttpServletRequest request) throws BaseException {

        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);

        // sessionにある前画面の検索条件で再度検索する
        HealthInfoReferenceDto referDto = sessionComponent
                .getValue(request.getSession(), "healthInfoReferenceDto",
                        HealthInfoReferenceDto.class)
                .orElseThrow(() -> new SystemException(ILLEGAL_ACCESS_ERROR,
                        "session情報が不正です"));
        return new ModelAndView(healthInfoReferenceService.excelDownload(referDto, seqUserId));
    }

    /**
     * CSVダウンロードを実行
     *
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @param response
     *     CSV の内容とダウンロード用のヘッダーを書き込む HTTP レスポンス
     * @throws BaseException
     *     CSV の生成、または一時ファイルの取得やアップロードに失敗した場合
     * @throws SystemException
     *     セッションに検索条件が保存されていない場合、または CSV を HTTP レスポンスに出力できない場合
     */
    @GetMapping("/csvdownload")
    public void csvDownload(HttpServletRequest request, HttpServletResponse response)
            throws BaseException {

        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);
        // sessionにある前画面の検索条件で再度検索する
        HealthInfoReferenceDto referDto = sessionComponent
                .getValue(request.getSession(), "healthInfoReferenceDto",
                        HealthInfoReferenceDto.class)
                .orElseThrow(() -> new SystemException(ILLEGAL_ACCESS_ERROR,
                        "session情報が不正です"));
        healthInfoReferenceService.csvDownload(referDto, seqUserId, response);
    }
}
