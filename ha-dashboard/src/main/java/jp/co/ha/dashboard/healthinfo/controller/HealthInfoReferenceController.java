package jp.co.ha.dashboard.healthinfo.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_REFERNCE;

import java.io.File;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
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
import org.springframework.web.util.UriComponentsBuilder;

import jp.co.ha.business.db.crud.read.HealthInfoFileSettingSearchService;
import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.healthInfo.HealthInfoGraphModel;
import jp.co.ha.business.healthInfo.service.HealthInfoGraphService;
import jp.co.ha.business.healthInfo.service.annotation.ReferenceDownloadCsv;
import jp.co.ha.business.healthInfo.service.annotation.ReferenceDownloadExcel;
import jp.co.ha.business.io.file.csv.model.HealthInfoCsvDownloadModel;
import jp.co.ha.business.io.file.excel.model.ReferenceExcelComponent;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.io.file.excel.ExcelConfig.ExcelConfigBuilder;
import jp.co.ha.common.io.file.excel.ExcelConfig;
import jp.co.ha.common.io.file.excel.service.ExcelDownloadService;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoReferenceForm;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoReferService;
import jp.co.ha.dashboard.healthinfo.validate.HealthInfoReferenceValidator;
import jp.co.ha.dashboard.login.auth.DashboardAuthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康管理_健康情報照会画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("healthinforeference")
public class HealthInfoReferenceController implements BaseWebController {

    /** 利用者の健康情報を検索し、一覧表示と CSV 出力に必要なデータを整えるサービス */
    private final HealthInfoReferService service;
    /** 照会結果を Excel ダウンロード用のビューに変換するサービス */
    private final ExcelDownloadService<ReferenceExcelComponent> excelDownloadService;
    /** 照会結果を利用者の設定に従って CSV に書き出すサービス */
    private final CsvDownloadService<HealthInfoCsvDownloadModel> csvDownloadService;
    /** 利用者 ID を取得し、照会結果のダウンロードに再利用する検索条件を保存するコンポーネント */
    private final SessionComponent sessionComponent;
    /** 照会結果のダウンロードに適用する利用者のファイル設定を取得するサービス */
    private final HealthInfoFileSettingSearchService healthInfoFileSettingSearchService;
    /** システム情報設定 */
    private final SystemProperties systemConfig;
    /** 照会結果の体重や BMI の推移をグラフに表示するためのサービス */
    private final HealthInfoGraphService healthInfoGraphService;
    /** ダウンロードした健康情報の CSV を S3 に保存するコンポーネント */
    private final AwsS3Component s3;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param service
     *     利用者の健康情報を検索し、一覧表示と CSV 出力に必要なデータを整えるサービス
     * @param excelDownloadService
     *     照会結果を Excel ダウンロード用のビューに変換するサービス
     * @param csvDownloadService
     *     照会結果を利用者の設定に従って CSV に書き出すサービス
     * @param sessionComponent
     *     利用者 ID を取得し、照会結果のダウンロードに再利用する検索条件を保存するコンポーネント
     * @param healthInfoFileSettingSearchService
     *     照会結果のダウンロードに適用する利用者のファイル設定を取得するサービス
     * @param systemConfig
     *     システム情報設定
     * @param healthInfoGraphService
     *     照会結果の体重や BMI の推移をグラフに表示するためのサービス
     * @param s3
     *     ダウンロードした健康情報の CSV を S3 に保存するコンポーネント
     */
    HealthInfoReferenceController(HealthInfoReferService service,
            @ReferenceDownloadExcel ExcelDownloadService<ReferenceExcelComponent> excelDownloadService,
            @ReferenceDownloadCsv CsvDownloadService<HealthInfoCsvDownloadModel> csvDownloadService,
            SessionComponent sessionComponent,
            HealthInfoFileSettingSearchService healthInfoFileSettingSearchService,
            SystemProperties systemConfig, HealthInfoGraphService healthInfoGraphService,
            AwsS3Component s3) {
        this.service = service;
        this.excelDownloadService = excelDownloadService;
        this.csvDownloadService = csvDownloadService;
        this.sessionComponent = sessionComponent;
        this.healthInfoFileSettingSearchService = healthInfoFileSettingSearchService;
        this.systemConfig = systemConfig;
        this.healthInfoGraphService = healthInfoGraphService;
        this.s3 = s3;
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
     *     健康情報 ID または登録日範囲を指定する検索フォーム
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

        // ページング情報を取得(1ページあたりの表示件数は設定ファイルより取得)
        Pageable pageable = PagingViewFactory.getPageable(page, systemConfig.paging());

        Long seqUserId = DashboardAuthInfo.requireUserId(request);

        HealthInfoReferenceDto dto = new HealthInfoReferenceDto();
        if (StringUtil.hasValue(form.getSeqHealthInfoId())) {
            dto.setSeqHealthInfoId(Long.valueOf(form.getSeqHealthInfoId()));
        }
        dto.setHealthInfoRegDateSelectFlag(form.getHealthInfoRegDateSelectFlag());
        dto.setFromHealthInfoRegDate(form.getFromHealthInfoRegDate());
        dto.setToHealthInfoRegDate(form.getToHealthInfoRegDate());

        List<HealthInfoReferenceDto> resultList = service.getHealthInfoResponseList(dto,
                seqUserId, pageable);

        // 検索処理実行フラグを設定
        model.addAttribute("isRefered", true);
        // 検索情報を設定
        model.addAttribute("form", dto);
        // 検索結果有無を設定
        model.addAttribute("hasResult", !CollectionUtil.isEmpty(resultList));
        // ログイン中ユーザの健康情報リストを設定
        model.addAttribute("resultList", resultList);
        // ページング情報を設定
        model.addAttribute("paging", PagingViewFactory.getPageView(pageable, pagingPath(form),
                service.getCount(dto, seqUserId)));

        healthInfoGraphService.putGraph(model, () -> {

            HealthInfoGraphModel graphModel = new HealthInfoGraphModel();
            resultList.stream()
                    .sorted(Comparator.comparing(
                            HealthInfoReferenceDto::getHealthInfoRegDate))
                    .forEach(e -> {
                        graphModel.addHealthInfoRegDate(e.getHealthInfoRegDate());
                        graphModel.addWeight(e.getWeight());
                        graphModel.addBmi(e.getBmi());
                        graphModel.addStandardWeight(e.getStandardWeight());
                    });

            return graphModel;
        });

        // sessionに検索条件を設定
        sessionComponent.setValue(request.getSession(), "healthInfoReferenceDto", dto);

        return getView(model, HEALTH_INFO_REFERNCE);
    }

    /**
     * 指定された検索条件だけを引き継ぐページ移動用のパスを作成する。
     *
     * @param form
     *     検証済みの検索条件
     * @return ページ番号を付加する前のパス
     */
    private static String pagingPath(HealthInfoReferenceForm form) {
        var path = UriComponentsBuilder.fromPath("/healthinforeference/refer")
                .queryParam("healthInfoRegDateSelectFlag", form.getHealthInfoRegDateSelectFlag())
                .queryParam("fromHealthInfoRegDate", form.getFromHealthInfoRegDate());
        if (StringUtil.hasValue(form.getSeqHealthInfoId())) {
            path.queryParam("seqHealthInfoId", form.getSeqHealthInfoId());
        }
        if (form.getToHealthInfoRegDate() != null) {
            path.queryParam("toHealthInfoRegDate", form.getToHealthInfoRegDate());
        }
        return path.queryParam("page").build().encode().toUriString();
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

        Long seqUserId = DashboardAuthInfo.requireUserId(request);

        // sessionにある前画面の検索条件で再度検索する
        HealthInfoReferenceDto referDto = sessionComponent
                .getValue(request.getSession(), "healthInfoReferenceDto",
                        HealthInfoReferenceDto.class)
                .orElseThrow(() -> new SystemException(ILLEGAL_ACCESS_ERROR,
                        "session情報が不正です"));
        List<HealthInfoReferenceDto> resultList = service
                .getHealthInfoResponseList(referDto, seqUserId, null);

        ReferenceExcelComponent component = new ReferenceExcelComponent();
        component.setResultList(resultList);

        return new ModelAndView(
                excelDownloadService.download(component, getExcelConfig(seqUserId)));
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

        Long seqUserId = DashboardAuthInfo.requireUserId(request);
        // sessionにある前画面の検索条件で再度検索する
        HealthInfoReferenceDto referDto = sessionComponent
                .getValue(request.getSession(), "healthInfoReferenceDto",
                        HealthInfoReferenceDto.class)
                .orElseThrow(() -> new SystemException(ILLEGAL_ACCESS_ERROR,
                        "session情報が不正です"));
        List<HealthInfoReferenceDto> resultList = service
                .getHealthInfoResponseList(referDto, seqUserId, null);

        // 健康情報ファイル設定情報 取得
        HealthInfoFileSetting fileSetting = healthInfoFileSettingSearchService
                .findById(seqUserId).get();
        // CSV設定情報取得
        CsvDownloadOptions conf = service.getCsvDownloadOptions(fileSetting);

        csvDownloadService.download(response, conf,
                service.toModelList(seqUserId, resultList));

        // S3にCSVファイルをアップロードする
        // 一時ダウンロードファイル
        File file = conf.file().toFile();
        String s3Key = new StringJoiner(StringUtil.THRASH)
                .add(AwsS3Key.HEALTHINFO_FILE_REFERENCE.getValue())
                .add(seqUserId.toString())
                .add(file.getName())
                .toString();
        s3.putFile(s3Key, file);
    }

    /**
     * Excel設定情報を取得
     *
     * @param seqUserId
     *     ユーザID
     * @return Excel設定情報
     * @throws BaseException
     *     照会結果の Excel 出力設定を取得できない場合
     */
    private ExcelConfig getExcelConfig(Long seqUserId) throws BaseException {

        // 健康情報ファイル設定情報 取得
        HealthInfoFileSetting fileSetting = healthInfoFileSettingSearchService
                .findById(seqUserId).get();

        return new ExcelConfigBuilder(null)
                .hasHeader(fileSetting.getHeaderFlag())
                .hasFooter(fileSetting.getFooterFlag())
                .useMask(fileSetting.getMaskFlag())
                .build();
    }

}
