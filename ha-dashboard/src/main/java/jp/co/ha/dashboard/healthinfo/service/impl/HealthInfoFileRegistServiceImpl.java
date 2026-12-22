package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthinfo.service.HealthSubmissionService;
import jp.co.ha.business.healthinfo.validator.HealthSubmissionValidator;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.service.CsvUploadService;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.validator.ValidateErrorResult.ValidateError;
import jp.co.ha.common.validator.ValidateErrorResult;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvUploadModel;
import jp.co.ha.dashboard.healthinfo.service.HealthFileStorageService;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoFileRegistService;
import jp.co.ha.dashboard.healthinfo.service.annotation.HealthInfoUploadCsv;

/**
 * 健康情報ファイル入力画面サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoFileRegistServiceImpl implements HealthInfoFileRegistService {

    /** 健康情報の登録依頼 */
    private final HealthSubmissionService healthSubmissionService;
    /** CSV の形式検証 */
    private final BeanValidator beanValidator;
    /** CSV の読み込み */
    private final CsvUploadService<HealthInfoCsvUploadModel> csvUploadService;
    /** 確認済み CSV の一時保存 */
    private final HealthFileStorageService healthFileStorageService;

    /**
     * 業務処理と画面の入出力に必要な依存関係を受け取る。
     *
     * @param healthSubmissionService
     *     健康情報の登録依頼
     * @param beanValidator
     *     CSV の形式検証
     * @param csvUploadService
     *     CSV の読み込み
     * @param healthFileStorageService
     *     確認済み CSV の一時保存
     */
    HealthInfoFileRegistServiceImpl(HealthSubmissionService healthSubmissionService,
            BeanValidator beanValidator,
            @HealthInfoUploadCsv CsvUploadService<HealthInfoCsvUploadModel> csvUploadService,
            HealthFileStorageService healthFileStorageService) {
        this.healthSubmissionService = healthSubmissionService;
        this.beanValidator = beanValidator;
        this.csvUploadService = csvUploadService;
        this.healthFileStorageService = healthFileStorageService;
    }

    @Override
    public String confirm(MultipartFile file, Long seqUserId, Model model) throws BaseException {
        List<HealthInfoCsvUploadModel> modelList = csvUploadService.upload(file);
        formatCheck(modelList, seqUserId);
        String fileName = healthFileStorageService.stage(seqUserId, file);
        model.addAttribute("modelList", modelList);
        model.addAttribute("count", modelList.size());
        return fileName;
    }

    @Override
    public RegistrationResult complete(Long seqUserId, String fileName) throws BaseException {
        List<HealthInfoCsvUploadModel> modelList = csvUploadService
                .read(healthFileStorageService.open(seqUserId, fileName));
        if (CollectionUtil.isEmpty(modelList)) {
            throw new SystemException(ILLEGAL_ACCESS_ERROR, "session情報が不正です");
        }
        formatCheck(modelList, seqUserId);
        return regist(modelList, seqUserId);
    }

    @Override
    public String sessionKey(Long seqUserId) {
        return healthFileStorageService.sessionKey(seqUserId);
    }

    @Override
    public void remove(Long seqUserId, String fileName) throws BaseException {
        healthFileStorageService.remove(seqUserId, fileName);
    }

    @Override
    public void formatCheck(List<HealthInfoCsvUploadModel> modelList, Long seqUserId)
            throws BaseException {

        for (int i = 0; i < modelList.size(); i++) {
            HealthInfoCsvUploadModel model = modelList.get(i);
            ValidateErrorResult result = beanValidator.validate(model);

            HealthSubmissionValidator.verifyRow(model.getSeqUserId(), seqUserId, i + 1);
            if (result.hasError()) {
                ValidateError error = result.getFirst();
                throw new BusinessException(ILLEGAL_ACCESS_ERROR,
                        ++i + "行目のファイルフォーマットが不正です " + error.message());
            }
            try {
                if (!composition(model).validFor(new BigDecimal(model.getWeight()))) {
                    throw new BusinessException(ILLEGAL_ACCESS_ERROR, (i + 1) + "行目の体組成が範囲外です");
                }
            } catch (NumberFormatException invalid) {
                throw new BusinessException(ILLEGAL_ACCESS_ERROR, (i + 1) + "行目の数値形式が不正です");
            }
        }
    }

    @Override
    public RegistrationResult regist(List<HealthInfoCsvUploadModel> modelList, Long seqUserId)
            throws BaseException {
        int successCount = healthSubmissionService.submitAll(() -> toRequestList(modelList), seqUserId);
        return new RegistrationResult(successCount, modelList.size() - successCount);
    }

    /**
     * CSVの任意列を未登録と数値に分ける。
     *
     * @param row
     *     確認または登録する明細
     * @return 体組成
     */
    private static BodyComposition composition(HealthInfoCsvUploadModel row) {
        return new BodyComposition(decimal(row.getBodyFatPercentage()), decimal(row.getMuscleMass()),
                decimal(row.getWaistCircumference()));
    }

    /**
     * 空欄または符号なしの十進数を読み込む。
     *
     * @param value
     *     CSVの列
     * @return 実測値。空欄はnull
     * @throws NumberFormatException
     *     空欄以外で小数の形式が不正な場合
     */
    private static BigDecimal decimal(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        if (!value.matches("[0-9]{1,3}([.][0-9]{1,3})?")) {
            throw new NumberFormatException("体組成の数値形式が不正です");
        }
        return new BigDecimal(value);
    }

    /**
     * 健康情報CSVアップロードモデルリストから健康情報登録APIリクエストのリストに変換する
     *
     * @param modelList
     *     健康情報CSVアップロードモデルリスト
     * @return 健康情報登録APIリクエストリスト
     */
    private List<HealthInfoRegistApiRequest> toRequestList(
            List<HealthInfoCsvUploadModel> modelList) {

        return modelList.stream().map(e -> {
            HealthInfoRegistApiRequest request = new HealthInfoRegistApiRequest();

            request.setHeight(new BigDecimal(e.getHeight()));
            request.setWeight(new BigDecimal(e.getWeight()));

            var values = composition(e);
            request.setBodyFatPercentage(values.bodyFatPercentage());
            request.setMuscleMass(values.muscleMass());
            request.setWaistCircumference(values.waistCircumference());
            return request;
        }).collect(Collectors.toList());
    }
}
