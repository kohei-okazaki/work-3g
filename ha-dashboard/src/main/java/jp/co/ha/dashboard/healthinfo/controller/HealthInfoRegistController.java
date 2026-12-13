package jp.co.ha.dashboard.healthinfo.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.FILE_WRITE_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_INPUT;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MimeTypeUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.component.annotation.MultiSubmitToken;
import jp.co.ha.business.db.crud.read.HealthInfoFileSettingSearchService;
import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.business.dto.HealthInfoDto;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthInfo.service.annotation.HealthInfoDownloadCsv;
import jp.co.ha.business.healthInfo.service.annotation.HealthInfoDownloadExcel;
import jp.co.ha.business.io.file.csv.model.HealthInfoCsvDownloadModel;
import jp.co.ha.business.io.file.excel.model.HealthInfoExcelComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.CsvConfig;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.io.file.excel.ExcelConfig.ExcelConfigBuilder;
import jp.co.ha.common.io.file.excel.ExcelConfig;
import jp.co.ha.common.io.file.excel.service.ExcelDownloadService;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoService;
import jp.co.ha.dashboard.login.auth.DashboardAuthInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康管理_健康情報登録画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("healthinfo")
public class HealthInfoRegistController implements BaseWizardController<HealthInfoForm> {

    /** 入力された健康情報の登録、確認メールの依頼、ファイル出力用データの準備を行うサービス */
    private final HealthInfoService healthInfoService;
    /** 登録前の測定値と、ダウンロードする登録済みの健康情報を取得するサービス */
    private final HealthInfoSearchService healthInfoSearchService;
    /** 登録済みの健康情報を Excel ダウンロード用のビューに変換するサービス */
    private final ExcelDownloadService<HealthInfoExcelComponent> excelDownloadService;
    /** 登録済みの健康情報を利用者の出力設定に従って CSV に書き出すサービス */
    private final CsvDownloadService<HealthInfoCsvDownloadModel> csvDownloadService;
    /** 入力確認から登録完了まで利用者 ID と健康情報フォームを保持するコンポーネント */
    private final SessionComponent sessionComponent;
    /** 健康情報ファイル設定 */
    private final HealthInfoFileSettingSearchService healthInfoFileSettingSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoService
     *     入力された健康情報の登録、確認メールの依頼、ファイル出力用データの準備を行うサービス
     * @param healthInfoSearchService
     *     登録前の測定値と、ダウンロードする登録済みの健康情報を取得するサービス
     * @param excelDownloadService
     *     登録済みの健康情報を Excel ダウンロード用のビューに変換するサービス
     * @param csvDownloadService
     *     登録済みの健康情報を利用者の出力設定に従って CSV に書き出すサービス
     * @param sessionComponent
     *     入力確認から登録完了まで利用者 ID と健康情報フォームを保持するコンポーネント
     * @param healthInfoFileSettingSearchService
     *     健康情報ファイル設定
     */
    HealthInfoRegistController(HealthInfoService healthInfoService,
            HealthInfoSearchService healthInfoSearchService,
            @HealthInfoDownloadExcel ExcelDownloadService<HealthInfoExcelComponent> excelDownloadService,
            @HealthInfoDownloadCsv CsvDownloadService<HealthInfoCsvDownloadModel> csvDownloadService,
            SessionComponent sessionComponent,
            HealthInfoFileSettingSearchService healthInfoFileSettingSearchService) {
        this.healthInfoService = healthInfoService;
        this.healthInfoSearchService = healthInfoSearchService;
        this.excelDownloadService = excelDownloadService;
        this.csvDownloadService = csvDownloadService;
        this.sessionComponent = sessionComponent;
        this.healthInfoFileSettingSearchService = healthInfoFileSettingSearchService;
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
    @MultiSubmitToken(factory = true)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid HealthInfoForm form, BindingResult result,
            HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            // バリエーションエラーの場合
            return getView(model, HEALTH_INFO_INPUT);
        }

        // sessionに健康情報Form情報を保持
        sessionComponent.setValue(request.getSession(), "healthInfoForm", form);

        return getView(model, HEALTH_INFO_CONFIRM);
    }

    @Override
    @MultiSubmitToken(check = true)
    @PostMapping("/complete")
    public String complete(Model model, HealthInfoForm form, HttpServletRequest request)
            throws BaseException {

        // sessionより健康情報Form情報を取得
        HealthInfoForm healthInfoForm = sessionComponent
                .getValue(request.getSession(), "healthInfoForm", HealthInfoForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        HealthInfoDto dto = new HealthInfoDto(healthInfoForm.getHeight(),
                healthInfoForm.getWeight());

        Long seqUserId = DashboardAuthInfo.requireUserId(request);

        Optional<HealthInfo> lastHealthInfo = healthInfoSearchService
                .findLatestBySeqUserId(seqUserId);
        boolean isFirstReg = lastHealthInfo.isEmpty();
        model.addAttribute("isFirstReg", isFirstReg);

        lastHealthInfo.ifPresent(
                healthInfo -> healthInfoService.addModel(model, dto, healthInfo));

        // 健康情報登録処理を行う
        HealthInfoRegistApiResponse apiResponse = healthInfoService.regist(dto,
                seqUserId);

        if (ResultType.SUCCESS != apiResponse.getResultType()
                || apiResponse.getAccount() == null
                || !seqUserId.equals(apiResponse.getAccount().getSeqUserId())) {
            throw new BusinessException(ILLEGAL_ACCESS_ERROR, "登録結果の所有者を確認できません");
        }
        healthInfoService.sendHealthInfoMail(apiResponse);

        var registered = apiResponse.getHealthInfo();
        healthInfoForm.setSeqHealthInfoId(registered.getSeqHealthInfoId());
        healthInfoForm.setHeight(registered.getHeight());
        healthInfoForm.setWeight(registered.getWeight());
        healthInfoForm.setBmi(registered.getBmi());
        healthInfoForm.setStandardWeight(registered.getStandardWeight());
        model.addAttribute("healthInfo", healthInfoForm);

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
        Long seqUserId = DashboardAuthInfo.requireUserId(request);
        HealthInfoForm healthInfoForm = sessionComponent
                .getValue(request.getSession(), "healthInfoForm", HealthInfoForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        List<HealthInfo> healthInfoList = healthInfoSearchService
                .findByHealthInfoIdAndSeqUserId(healthInfoForm.getSeqHealthInfoId(),
                        seqUserId);
        if (CollectionUtil.isEmpty(healthInfoList)) {
            // レコードが見つからなかった場合
            throw new BusinessException(ILLEGAL_ACCESS_ERROR, "session情報が不正です");
        }
        HealthInfo entity = healthInfoList.getFirst();
        HealthInfoExcelComponent component = new HealthInfoExcelComponent();
        component.setHealthInfo(entity);

        return new ModelAndView(
                excelDownloadService.download(component, getExcelConfig(seqUserId)));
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
        Long seqUserId = DashboardAuthInfo.requireUserId(request);
        HealthInfoForm healthInfoForm = sessionComponent
                .getValue(request.getSession(), "healthInfoForm", HealthInfoForm.class)
                .orElseThrow(() -> new BusinessException(ILLEGAL_ACCESS_ERROR,
                        "不正リクエストエラーです"));

        List<HealthInfo> healthInfoList = healthInfoSearchService
                .findByHealthInfoIdAndSeqUserId(healthInfoForm.getSeqHealthInfoId(),
                        seqUserId);
        if (CollectionUtil.isEmpty(healthInfoList)) {
            // レコードが見つからなかった場合
            throw new BusinessException(ILLEGAL_ACCESS_ERROR, "session情報が不正です");
        }

        // 健康情報ファイル設定情報 取得
        HealthInfoFileSetting fileSetting = healthInfoFileSettingSearchService
                .findById(seqUserId).get();
        // CSV設定情報取得
        CsvConfig conf = healthInfoService.getCsvConfig(fileSetting);

        response.setContentType(
                MimeTypeUtils.APPLICATION_OCTET_STREAM_VALUE + ";charset="
                        + conf.getCharset().getValue());
        response.setHeader("Content-Disposition",
                "attachment; filename=" + conf.getFileName());

        try {
            csvDownloadService.download(response.getWriter(), conf,
                    healthInfoService.toModelList(healthInfoList));
        } catch (IOException e) {
            throw new SystemException(FILE_WRITE_ERROR, "ファイルの出力処理に失敗しました", e);
        }
    }

    /**
     * Excel設定情報を取得
     *
     * @param seqUserId
     *     ユーザID
     * @return Excel設定情報
     * @throws BaseException
     *     健康情報の Excel 出力設定を取得できない場合
     */
    private ExcelConfig getExcelConfig(Long seqUserId) throws BaseException {

        // 健康情報ファイル設定情報 取得
        HealthInfoFileSetting fileSetting = healthInfoFileSettingSearchService
                .findById(seqUserId).get();

        return new ExcelConfigBuilder(null)
                .hasHeader(fileSetting.getHeaderFlag())
                .hasFooter(fileSetting.getHeaderFlag())
                .useMask(fileSetting.getHeaderFlag())
                .build();
    }

    /**
     * 画面で入力する項目だけをバインド対象にする。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("healthInfoForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("height", "weight");
    }
}
