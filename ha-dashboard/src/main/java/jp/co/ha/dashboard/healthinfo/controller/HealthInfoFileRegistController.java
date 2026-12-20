package jp.co.ha.dashboard.healthinfo.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_FILE_COMPLETE;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_FILE_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_FILE_INPUT;

import java.util.List;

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
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.service.CsvUploadService;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.web.controller.BaseWizardController;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvUploadModel;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoFileForm;
import jp.co.ha.dashboard.healthinfo.service.HealthFileStorageService;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoFileRegistService;
import jp.co.ha.dashboard.healthinfo.service.annotation.HealthInfoUploadCsv;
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


    /** 健康情報CSVアップロードサービス */
    private final CsvUploadService<HealthInfoCsvUploadModel> csvUploadService;
    /** CSV の入力値を検証し、健康情報を行ごとに登録するサービス */
    private final HealthInfoFileRegistService fileService;
    /** 本人が確認したファイル名をセッションで管理するコンポーネント */
    private final SessionComponent sessionComponent;
    /** 登録前の健康情報 CSV を S3 に一時保存し、登録時に取得・削除するコンポーネント */
    private final HealthFileStorageService storage;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param csvUploadService
     *     健康情報CSVアップロードサービス
     * @param fileService
     *     CSV の入力値を検証し、健康情報を行ごとに登録するサービス
     * @param sessionComponent
     *     本人が確認したファイル名をセッションで管理するコンポーネント
     * @param storage
     *     登録前の健康情報 CSV を S3 に一時保存し、登録時に取得・削除するコンポーネント
     */
    HealthInfoFileRegistController(
            @HealthInfoUploadCsv CsvUploadService<HealthInfoCsvUploadModel> csvUploadService,
            HealthInfoFileRegistService fileService, SessionComponent sessionComponent,
            HealthFileStorageService storage) {
        this.csvUploadService = csvUploadService;
        this.fileService = fileService;
        this.sessionComponent = sessionComponent;
        this.storage = storage;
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
    @MultiSubmitToken(factory = true)
    @PostMapping("/confirm")
    public String confirm(Model model, @Valid HealthInfoFileForm form,
            BindingResult result, HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            // validationエラーの場合
            return getView(model, HEALTH_INFO_FILE_INPUT);
        }

        Long seqUserId = DashboardAuthInfo.requireUserId(request);

        // Formの健康情報CSVからmodelリストを読み取る
        List<HealthInfoCsvUploadModel> modelList = csvUploadService
                .upload(form.getMultipartFile());

        try {
            fileService.formatCheck(modelList, seqUserId);
        } catch (RowOwnerMismatchException e) {
            // 入力画面を再表示しても多重送信トークンが発行されるため、以前の確認分を確定対象から外す。
            var session = request.getSession(false);
            if (session != null) {
                sessionComponent.removeValue(session, storage.sessionKey(seqUserId));
            }
            result.rejectValue("multipartFile", "validate.message.CsvUserIdMismatch",
                    new Object[] { e.getLine() }, null);
            return getView(model, HEALTH_INFO_FILE_INPUT);
        }
        String fileName = storage.stage(seqUserId, form.getMultipartFile());

        // アップロードファイル名を設定
        sessionComponent.setValue(request.getSession(), storage.sessionKey(seqUserId),
                fileName);

        model.addAttribute("modelList", modelList);
        model.addAttribute("count", modelList.size());

        return getView(model, HEALTH_INFO_FILE_CONFIRM);
    }

    @Override
    @MultiSubmitToken(check = true)
    @PostMapping("/complete")
    public String complete(Model model, HealthInfoFileForm form,
            HttpServletRequest request) throws BaseException {

        Long seqUserId = DashboardAuthInfo.requireUserId(request);

        String fileName = sessionComponent
                .getValue(request.getSession(), storage.sessionKey(seqUserId),
                        String.class)
                .orElseThrow(() -> new BusinessException(
                        ILLEGAL_ACCESS_ERROR, "リクエスト情報が不正です セッションキー"
                                + storage.sessionKey(seqUserId) + "が存在しない"));

        List<HealthInfoCsvUploadModel> modelList = csvUploadService
                .read(storage.open(seqUserId, fileName));

        if (CollectionUtil.isEmpty(modelList)) {
            throw new SystemException(ILLEGAL_ACCESS_ERROR,
                    "session情報が不正です");
        }

        fileService.formatCheck(modelList, seqUserId);
        var result = fileService.regist(modelList, seqUserId);

        if (result.allSucceeded()) {
            sessionComponent.removeValue(request.getSession(),
                    storage.sessionKey(seqUserId));
            storage.remove(seqUserId, fileName);
        }

        model.addAttribute("registrationResult", result);
        return getView(model, HEALTH_INFO_FILE_COMPLETE);
    }
}
