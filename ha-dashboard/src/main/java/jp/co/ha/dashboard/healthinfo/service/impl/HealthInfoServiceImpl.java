package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.business.healthinfo.service.HealthInfoCalcService;
import jp.co.ha.business.healthinfo.service.HealthSubmissionService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvDownloadModel;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoMailService;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoService;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康情報登録画面サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoServiceImpl implements HealthInfoService {

    /** 登録完了メール */
    private final HealthInfoMailService healthInfoMailService;
    /** 体重差の判定 */
    private final HealthInfoCalcService healthInfoCalcService;
    /** 健康情報の登録依頼 */
    private final HealthSubmissionService submission;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoMailService
     *     登録完了メール
     * @param healthInfoCalcService
     *     体重差の判定
     * @param submission
     *     健康情報の登録依頼
     */
    public HealthInfoServiceImpl(HealthInfoMailService healthInfoMailService,
            HealthInfoCalcService healthInfoCalcService,
            HealthSubmissionService submission) {
        this.healthInfoMailService = healthInfoMailService;
        this.healthInfoCalcService = healthInfoCalcService;
        this.submission = submission;
    }

    @Override
    public void addModel(Model model, HealthInfoDto dto, HealthInfo lastHealthInfo) {
        model.addAttribute("beforeWeight", lastHealthInfo.getWeight());
        model.addAttribute("diffWeight", getDiffWeight(dto, lastHealthInfo));
        model.addAttribute("resultMessage", getDiffStatus(dto, lastHealthInfo));
    }

    @Override
    public List<HealthInfoCsvDownloadModel> toModelList(List<HealthInfo> healthInfo) {
        return healthInfo.stream().map(e -> {
            HealthInfoCsvDownloadModel model = new HealthInfoCsvDownloadModel();
            model.setSeqUserId(e.getSeqUserId());
            model.setHeight(e.getHeight());
            model.setWeight(e.getWeight());
            model.setBmi(e.getBmi());
            model.setStandardWeight(e.getStandardWeight());
            model.setHealthInfoRegDate(e.getHealthInfoRegDate());
            return model;
        }).collect(Collectors.toList());
    }

    @Override
    public HealthInfoRegistApiResponse regist(HealthInfoDto dto, Long seqUserId)
            throws BaseException {
        return submission.submit(dto, seqUserId);
    }

    @Override
    public void sendHealthInfoMail(HealthInfoRegistApiResponse apiResponse)
            throws BaseException {
        healthInfoMailService.sendHealthInfoMail(apiResponse);
    }

    @Override
    public CsvDownloadOptions getCsvDownloadOptions(HealthInfoFileSetting entity) throws BaseException {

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

}
