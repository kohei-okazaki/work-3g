package jp.co.ha.dashboard.healthinfo.service;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;
import org.springframework.web.servlet.View;

import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.business.healthinfo.service.HealthHistoryService;
import jp.co.ha.business.healthinfo.service.HealthInfoCalcService;
import jp.co.ha.business.healthinfo.service.HealthSubmissionService;
import jp.co.ha.business.healthinfo.validator.HealthSubmissionValidator;
import jp.co.ha.business.io.file.excel.model.HealthInfoExcelComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.io.file.excel.ExcelConfig.ExcelConfigBuilder;
import jp.co.ha.common.io.file.excel.ExcelConfig;
import jp.co.ha.common.io.file.excel.service.ExcelDownloadService;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvDownloadModel;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.dashboard.healthinfo.service.annotation.HealthInfoDownloadCsv;
import jp.co.ha.dashboard.healthinfo.service.annotation.HealthInfoDownloadExcel;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康情報登録画面サービス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoRegistService {

    /** 登録完了メールの送信 */
    private final HealthInfoMailService healthInfoMailService;
    /** 体重差の判定 */
    private final HealthInfoCalcService healthInfoCalcService;
    /** 健康情報の登録依頼 */
    private final HealthSubmissionService healthSubmissionService;
    /** 本人の登録履歴と出力設定 */
    private final HealthHistoryService healthHistoryService;
    /** 登録結果の Excel 出力 */
    private final ExcelDownloadService<HealthInfoExcelComponent> excelDownloadService;
    /** 登録結果の CSV 出力 */
    private final CsvDownloadService<HealthInfoCsvDownloadModel> csvDownloadService;

    /**
     * 業務処理と画面の入出力に必要な依存関係を受け取る。
     *
     * @param healthInfoMailService
     *     登録完了メールの送信
     * @param healthInfoCalcService
     *     体重差の判定
     * @param healthSubmissionService
     *     健康情報の登録依頼
     * @param healthHistoryService
     *     本人の登録履歴と出力設定
     * @param excelDownloadService
     *     登録結果の Excel 出力
     * @param csvDownloadService
     *     登録結果の CSV 出力
     */
    HealthInfoRegistService(HealthInfoMailService healthInfoMailService,
            HealthInfoCalcService healthInfoCalcService,
            HealthSubmissionService healthSubmissionService,
            HealthHistoryService healthHistoryService,
            @HealthInfoDownloadExcel ExcelDownloadService<HealthInfoExcelComponent> excelDownloadService,
            @HealthInfoDownloadCsv CsvDownloadService<HealthInfoCsvDownloadModel> csvDownloadService) {
        this.healthInfoMailService = healthInfoMailService;
        this.healthInfoCalcService = healthInfoCalcService;
        this.healthSubmissionService = healthSubmissionService;
        this.healthHistoryService = healthHistoryService;
        this.excelDownloadService = excelDownloadService;
        this.csvDownloadService = csvDownloadService;
    }

    /**
     * 前回の登録と比較し、登録結果の所有者を確認してから完了メールを送る。
     *
     * @param healthInfoForm
     *     確認済みの入力
     * @param seqUserId
     *     認証済みのユーザID
     * @param model
     *     完了画面
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void complete(HealthInfoForm healthInfoForm, Long seqUserId, Model model) throws BaseException {
        HealthInfoDto dto = new HealthInfoDto(healthInfoForm.getHeight(),
                healthInfoForm.getWeight(), new BodyComposition(healthInfoForm.getBodyFatPercentage(),
                        healthInfoForm.getMuscleMass(), healthInfoForm.getWaistCircumference()));

        Optional<HealthInfo> lastHealthInfo = healthHistoryService.latest(seqUserId);
        boolean isFirstReg = lastHealthInfo.isEmpty();
        model.addAttribute("isFirstReg", isFirstReg);

        lastHealthInfo.ifPresent(healthInfo -> addModel(model, dto, healthInfo));

        HealthInfoRegistApiResponse apiResponse = regist(dto, seqUserId);

        HealthSubmissionValidator.verifyOwner(apiResponse, seqUserId);
        sendHealthInfoMail(apiResponse);

        var registered = apiResponse.getHealthInfo();
        healthInfoForm.setSeqHealthInfoId(registered.getSeqHealthInfoId());
        healthInfoForm.setHeight(registered.getHeight());
        healthInfoForm.setWeight(registered.getWeight());
        healthInfoForm.setBodyFatPercentage(registered.getBodyFatPercentage());
        healthInfoForm.setMuscleMass(registered.getMuscleMass());
        healthInfoForm.setWaistCircumference(registered.getWaistCircumference());
        healthInfoForm.setBodyFatMass(registered.getBodyFatMass());
        healthInfoForm.setLeanBodyMass(registered.getLeanBodyMass());
        healthInfoForm.setBmi(registered.getBmi());
        healthInfoForm.setStandardWeight(registered.getStandardWeight());
        model.addAttribute("healthInfo", healthInfoForm);
    }

    /**
     * 本人の健康情報を Excel 出力用のビューに変換する。
     *
     * @param seqHealthInfoId
     *     確認済みの登録結果の健康情報ID
     * @param seqUserId
     *     認証済みのユーザID
     * @return Excel ダウンロード用のビュー
     * @throws BaseException
     *     対象の取得または Excel の出力準備に失敗した場合
     */
    public View excelDownload(Long seqHealthInfoId, Long seqUserId) throws BaseException {
        List<HealthInfo> healthInfoList = healthHistoryService.forDownload(seqHealthInfoId, seqUserId);
        HealthInfoExcelComponent healthInfoExcelComponent = new HealthInfoExcelComponent();
        healthInfoExcelComponent.setHealthInfo(healthInfoList.getFirst());
        return excelDownloadService.download(healthInfoExcelComponent, getExcelConfig(seqUserId));
    }

    /**
     * 本人の健康情報を CSV 形式で出力する。
     *
     * @param seqHealthInfoId
     *     確認済みの登録結果の健康情報ID
     * @param seqUserId
     *     認証済みのユーザID
     * @param response
     *     CSV の出力先
     * @throws BaseException
     *     出力対象の取得または CSV の出力に失敗した場合
     */
    public void csvDownload(Long seqHealthInfoId, Long seqUserId, HttpServletResponse response)
            throws BaseException {
        List<HealthInfo> healthInfoList = healthHistoryService.forDownload(seqHealthInfoId, seqUserId);
        CsvDownloadOptions options = getCsvDownloadOptions(healthHistoryService.settings(seqUserId));
        csvDownloadService.download(response, options, toModelList(healthInfoList));
    }

    /**
     * Modelに表示用のメッセージを追加する
     *
     * @param model
     *     前回と今回の体重の差分を表示する登録画面のモデル
     * @param dto
     *     健康情報DTO
     * @param lastHealthInfo
     *     最後に登録した健康情報
     */
    public void addModel(Model model, HealthInfoDto dto, HealthInfo lastHealthInfo) {
        model.addAttribute("beforeWeight", lastHealthInfo.getWeight());
        model.addAttribute("diffWeight", getDiffWeight(dto, lastHealthInfo));
        model.addAttribute("resultMessage", getDiffStatus(dto, lastHealthInfo));
    }

    /**
     * 健康情報を登録する
     *
     * @param dto
     *     健康情報DTO
     * @param seqUserId
     *     ユーザID
     * @return 健康情報IDと計算済みの健康情報を含む API の応答
     * @throws BaseException
     *     健康情報登録 API が登録に失敗した場合、または通信ログを処理できない場合
     */
    public HealthInfoRegistApiResponse regist(HealthInfoDto dto, Long seqUserId)
            throws BaseException {
        return healthSubmissionService.submit(dto, seqUserId);
    }

    /**
     * 健康情報登録確認メールを送信する
     *
     * @param apiResponse
     *     健康情報登録APIレスポンス
     * @throws BaseException
     *     メール送信に失敗した場合
     */
    public void sendHealthInfoMail(HealthInfoRegistApiResponse apiResponse)
            throws BaseException {
        healthInfoMailService.sendHealthInfoMail(apiResponse);
    }

    /**
     * CSVモデルリストに変換する
     *
     * @param healthInfoList
     *     健康情報リスト
     * @return CSVモデルリスト
     */
    private List<HealthInfoCsvDownloadModel> toModelList(List<HealthInfo> healthInfoList) {
        return healthInfoList.stream().map(e -> {
            HealthInfoCsvDownloadModel model = new HealthInfoCsvDownloadModel();
            model.setSeqUserId(e.getSeqUserId());
            model.setHeight(e.getHeight());
            model.setWeight(e.getWeight());
            model.setBodyFatPercentage(e.getBodyFatPercentage());
            model.setMuscleMass(e.getMuscleMass());
            model.setWaistCircumference(e.getWaistCircumference());
            model.setBodyFatMass(BodyComposition.fatMass(e.getWeight(), e.getBodyFatPercentage()));
            model.setLeanBodyMass(BodyComposition.leanMass(e.getWeight(), e.getBodyFatPercentage()));
            model.setBmi(e.getBmi());
            model.setStandardWeight(e.getStandardWeight());
            model.setHealthInfoRegDate(e.getHealthInfoRegDate());
            return model;
        }).collect(Collectors.toList());
    }

    /**
     * CSV設定情報を取得する
     *
     * @param entity
     *     健康情報ファイル設定
     * @return 利用者のファイル設定を反映した CSV 出力設定
     * @throws BaseException
     *     登録結果の CSV 出力設定を構築できない場合
     */
    private CsvDownloadOptions getCsvDownloadOptions(HealthInfoFileSetting entity) throws BaseException {

        // ファイル名
        String fileName = "healthInfoRegist_" + DateTimeUtil
                .toString(DateTimeUtil.getSysDate(), YYYYMMDDHHMMSS_NOSEP)
                + FileExtension.CSV;
        Path file = Path.of(fileName);
        return new CsvDownloadOptions(file, entity.getHeaderFlag(), entity.getFooterFlag(),
                entity.getMaskFlag(), entity.getEnclosureCharFlag());
    }

    /**
     * 体重差より健康情報ステータスを返す
     *
     * @param dto
     *     健康情報DTO
     * @param healthInfo
     *     健康情報
     * @return 健康情報ステータス
     */
    private String getDiffStatus(HealthInfoDto dto, HealthInfo healthInfo) {
        return healthInfoCalcService
                .getHealthInfoStatus(dto.weight(), healthInfo.getWeight()).getValue();
    }

    /**
     * 体重差を返す
     *
     * @param dto
     *     健康情報DTO
     * @param healthInfo
     *     健康情報
     * @return 体重差
     */
    private BigDecimal getDiffWeight(HealthInfoDto dto, HealthInfo healthInfo) {
        return healthInfoCalcService.calcDiffWeight(healthInfo.getWeight(),
                dto.weight());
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
        HealthInfoFileSetting fileSetting = healthHistoryService.settings(seqUserId);

        return new ExcelConfigBuilder(null)
                .hasHeader(fileSetting.getHeaderFlag())
                .hasFooter(fileSetting.getHeaderFlag())
                .useMask(fileSetting.getHeaderFlag())
                .build();
    }
}
