package jp.co.ha.dashboard.healthinfo.service;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP_STRICT;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_STRICT;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;
import org.springframework.web.servlet.View;
import org.springframework.web.util.UriComponentsBuilder;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.healthinfo.service.HealthHistoryService;
import jp.co.ha.business.io.file.excel.model.ReferenceExcelComponent;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.io.file.excel.ExcelConfig.ExcelConfigBuilder;
import jp.co.ha.common.io.file.excel.ExcelConfig;
import jp.co.ha.common.io.file.excel.service.ExcelDownloadService;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvDownloadModel;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoGraphModel;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoReferenceForm;
import jp.co.ha.dashboard.healthinfo.service.annotation.ReferenceDownloadCsv;
import jp.co.ha.dashboard.healthinfo.service.annotation.ReferenceDownloadExcel;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康情報照会画面サービス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoReferenceService {

    /** 本人の登録履歴と出力設定 */
    private final HealthHistoryService healthHistoryService;
    /** 照会 CSV の出力先 */
    private final HealthInfoProperties healthInfoProperties;
    /** ページごとの表示件数 */
    private final SystemProperties systemProperties;
    /** 照会結果のグラフ表示 */
    private final HealthInfoGraphService healthInfoGraphService;
    /** ダウンロード済み CSV の保存 */
    private final HealthFileStorageService healthFileStorageService;
    /** 照会結果の Excel 出力 */
    private final ExcelDownloadService<ReferenceExcelComponent> excelDownloadService;
    /** 照会結果の CSV 出力 */
    private final CsvDownloadService<HealthInfoCsvDownloadModel> csvDownloadService;

    /**
     * 業務処理と画面の入出力に必要な依存関係を受け取る。
     *
     * @param healthHistoryService
     *     本人の登録履歴と出力設定
     * @param healthInfoProperties
     *     照会 CSV の出力先
     * @param systemProperties
     *     ページごとの表示件数
     * @param healthInfoGraphService
     *     照会結果のグラフ表示
     * @param healthFileStorageService
     *     ダウンロード済み CSV の保存
     * @param excelDownloadService
     *     照会結果の Excel 出力
     * @param csvDownloadService
     *     照会結果の CSV 出力
     */
    HealthInfoReferenceService(HealthHistoryService healthHistoryService,
            HealthInfoProperties healthInfoProperties,
            SystemProperties systemProperties,
            HealthInfoGraphService healthInfoGraphService,
            HealthFileStorageService healthFileStorageService,
            @ReferenceDownloadExcel ExcelDownloadService<ReferenceExcelComponent> excelDownloadService,
            @ReferenceDownloadCsv CsvDownloadService<HealthInfoCsvDownloadModel> csvDownloadService) {
        this.healthHistoryService = healthHistoryService;
        this.healthInfoProperties = healthInfoProperties;
        this.systemProperties = systemProperties;
        this.healthInfoGraphService = healthInfoGraphService;
        this.healthFileStorageService = healthFileStorageService;
        this.excelDownloadService = excelDownloadService;
        this.csvDownloadService = csvDownloadService;
    }

    /**
     * 検索条件を作成し、本人の一覧とページ情報、グラフを画面に設定する。
     *
     * @param form
     *     検証済みの検索フォーム
     * @param seqUserId
     *     認証済みのユーザID
     * @param page
     *     表示するページ
     * @param model
     *     照会画面の表示先
     * @return ダウンロード時にも使用する検索条件
     * @throws BaseException
     *     健康情報を照会できない場合
     */
    public HealthInfoReferenceDto refer(HealthInfoReferenceForm form, Long seqUserId, String page,
            Model model) throws BaseException {
        Pageable pageable = PagingViewFactory.getPageable(page, systemProperties.paging());

        HealthInfoReferenceDto dto = new HealthInfoReferenceDto();
        if (StringUtil.hasValue(form.getSeqHealthInfoId())) {
            dto.setSeqHealthInfoId(Long.valueOf(form.getSeqHealthInfoId()));
        }
        dto.setHealthInfoRegDateSelectFlag(form.getHealthInfoRegDateSelectFlag());
        dto.setFromHealthInfoRegDate(form.getFromHealthInfoRegDate());
        dto.setToHealthInfoRegDate(form.getToHealthInfoRegDate());

        List<HealthInfoReferenceDto> resultList = getHealthInfoResponseList(dto,
                seqUserId, pageable);

        model.addAttribute("isRefered", true);
        model.addAttribute("form", dto);
        model.addAttribute("hasResult", !CollectionUtil.isEmpty(resultList));
        model.addAttribute("resultList", resultList);
        model.addAttribute("paging", PagingViewFactory.getPageView(pageable, pagingPath(form),
                getCount(dto, seqUserId)));

        healthInfoGraphService.putGraph(model, () -> {

            HealthInfoGraphModel graphModel = new HealthInfoGraphModel();
            resultList.stream()
                    .sorted(Comparator.comparing(
                            HealthInfoReferenceDto::getHealthInfoRegDate))
                    .forEach(e -> {
                        graphModel.addHealthInfoRegDate(e.getHealthInfoRegDate());
                        graphModel.addWeight(e.getWeight());
                        graphModel.addComposition(new BodyComposition(e.getBodyFatPercentage(),
                                e.getMuscleMass(), e.getWaistCircumference()).metrics(e.getWeight()));
                        graphModel.addBmi(e.getBmi());
                        graphModel.addStandardWeight(e.getStandardWeight());
                    });

            return graphModel;
        });
        return dto;
    }

    /**
     * 本人の健康情報を Excel 出力用のビューに変換する。
     *
     * @param referDto
     *     画面で確認した検索条件
     * @param seqUserId
     *     認証済みのユーザID
     * @return Excel ダウンロード用のビュー
     * @throws BaseException
     *     対象の取得または Excel の出力準備に失敗した場合
     */
    public View excelDownload(HealthInfoReferenceDto referDto, Long seqUserId) throws BaseException {
        ReferenceExcelComponent referenceExcelComponent = new ReferenceExcelComponent();
        referenceExcelComponent.setResultList(getHealthInfoResponseList(referDto, seqUserId, null));
        return excelDownloadService.download(referenceExcelComponent, getExcelConfig(seqUserId));
    }

    /**
     * 本人の健康情報を CSV 形式で出力する。
     *
     * @param referDto
     *     画面で確認した検索条件
     * @param seqUserId
     *     認証済みのユーザID
     * @param response
     *     CSV の出力先
     * @throws BaseException
     *     出力対象の取得または CSV の出力に失敗した場合
     */
    public void csvDownload(HealthInfoReferenceDto referDto, Long seqUserId, HttpServletResponse response)
            throws BaseException {
        List<HealthInfoReferenceDto> resultList = getHealthInfoResponseList(referDto, seqUserId, null);
        CsvDownloadOptions options = getCsvDownloadOptions(healthHistoryService.settings(seqUserId));
        csvDownloadService.download(response, options, toModelList(seqUserId, resultList));
        healthFileStorageService.archive(seqUserId, options.file().toFile());
    }

    /**
     * 利用者の健康情報を検索し、登録日時を画面表示用の形式に整形する。
     *
     * @param dto
     *     健康情報照会DTO
     * @param seqUserId
     *     ユーザID
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 照会画面に表示する健康情報のリスト
     * @throws BaseException
     *     指定条件で健康情報を検索できない場合
     */
    public List<HealthInfoReferenceDto> getHealthInfoResponseList(
            HealthInfoReferenceDto dto, Long seqUserId, Pageable pageable)
            throws BaseException {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("HEALTH_INFO_REG_DATE", DESC)
                .pageable(pageable)
                .build();
        return healthHistoryService.find(dto, seqUserId, selectOption).stream().map(e -> {

            HealthInfoReferenceDto result = new HealthInfoReferenceDto();
            // リクエストDTOを設定(検索条件部の設定)
            BeanUtil.copy(dto, result);

            // 健康情報Entityを設定
            BeanUtil.copy(e, result, (src, dest) -> {
                HealthInfo srcEntity = (HealthInfo) src;
                HealthInfoReferenceDto destDto = (HealthInfoReferenceDto) dest;

                destDto.setHealthInfoRegDate(DateTimeUtil
                        .toString(srcEntity.getHealthInfoRegDate(), YYYYMMDDHHMMSS));
            });

            result.setBodyFatMass(BodyComposition.fatMass(e.getWeight(), e.getBodyFatPercentage()));
            result.setLeanBodyMass(BodyComposition.leanMass(e.getWeight(), e.getBodyFatPercentage()));
            return result;
        }).collect(Collectors.toList());
    }

    /**
     * 健康情報IDまたは健康情報作成日時の範囲で絞り込み、本人の健康情報の件数を取得する。
     *
     * @param dto
     *     健康情報照会DTO
     * @param seqUserId
     *     ユーザID
     * @return 検索条件に一致する健康情報の件数
     * @throws BaseException
     *     検索条件に該当する健康情報の件数を取得できない場合
     */
    public long getCount(HealthInfoReferenceDto dto, Long seqUserId)
            throws BaseException {
        return healthHistoryService.count(dto, seqUserId);
    }

    /**
     * 指定した健康情報ファイル設定からCSV設定情報を返す
     *
     * @param entity
     *     健康情報ファイル設定
     * @return CSV設定情報
     * @throws BaseException
     *     照会結果の CSV 出力設定を構築できない場合
     */
    private CsvDownloadOptions getCsvDownloadOptions(HealthInfoFileSetting entity) throws BaseException {

        // ファイル名
        String fileName = DateTimeUtil.toString(DateTimeUtil.getSysDate(),
                YYYYMMDDHHMMSS_NOSEP_STRICT) + FileExtension.CSV;
        Path file = Path.of(healthInfoProperties.referenceFilePath(), entity.getSeqUserId().toString(), fileName);
        return new CsvDownloadOptions(file, entity.getHeaderFlag(), entity.getFooterFlag(),
                entity.getMaskFlag(), entity.getEnclosureCharFlag());
    }

    /**
     * 結果照会CSVモデルリストに変換する
     *
     * @param seqUserId
     *     ユーザID
     * @param resultList
     *     健康情報照会レスポンスリスト
     * @return 検索結果を利用者別の CSV に出力するための行データのリスト
     */
    private List<HealthInfoCsvDownloadModel> toModelList(Long seqUserId,
            List<HealthInfoReferenceDto> resultList) {
        return resultList.stream().map(e -> {
            HealthInfoCsvDownloadModel model = new HealthInfoCsvDownloadModel();
            model.setSeqUserId(seqUserId);
            model.setHeight(e.getHeight());
            model.setWeight(e.getWeight());
            model.setBodyFatPercentage(e.getBodyFatPercentage());
            model.setMuscleMass(e.getMuscleMass());
            model.setWaistCircumference(e.getWaistCircumference());
            model.setBodyFatMass(e.getBodyFatMass());
            model.setLeanBodyMass(e.getLeanBodyMass());
            model.setBmi(e.getBmi());
            model.setStandardWeight(e.getStandardWeight());
            model.setHealthInfoRegDate(DateTimeUtil.toLocalDateTime(
                    e.getHealthInfoRegDate(), YYYYMMDDHHMMSS_STRICT));

            return model;
        }).collect(Collectors.toList());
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
        HealthInfoFileSetting fileSetting = healthHistoryService.settings(seqUserId);

        return new ExcelConfigBuilder(null)
                .hasHeader(fileSetting.getHeaderFlag())
                .hasFooter(fileSetting.getFooterFlag())
                .useMask(fileSetting.getMaskFlag())
                .build();
    }
}
