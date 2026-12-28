package jp.co.ha.dashboard.healthinfo.service;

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
import jp.co.ha.dashboard.healthinfo.service.annotation.HealthInfoUploadCsv;

/**
 * 健康情報ファイル入力画面サービス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoFileRegistService {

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
    HealthInfoFileRegistService(HealthSubmissionService healthSubmissionService,
            BeanValidator beanValidator,
            @HealthInfoUploadCsv CsvUploadService<HealthInfoCsvUploadModel> csvUploadService,
            HealthFileStorageService healthFileStorageService) {
        this.healthSubmissionService = healthSubmissionService;
        this.beanValidator = beanValidator;
        this.csvUploadService = csvUploadService;
        this.healthFileStorageService = healthFileStorageService;
    }

    /**
     * CSV を検証して一時保存し、確認画面に明細を設定する。
     *
     * @param file
     *     登録用の CSV ファイル
     * @param seqUserId
     *     認証済みのユーザID
     * @param model
     *     確認画面の表示先
     * @return 検証済みのファイル名
     * @throws BaseException
     *     明細の検証または一時保存に失敗した場合
     */
    public String confirm(MultipartFile file, Long seqUserId, Model model) throws BaseException {
        List<HealthInfoCsvUploadModel> modelList = csvUploadService.upload(file);
        formatCheck(modelList, seqUserId);
        String fileName = healthFileStorageService.stage(seqUserId, file);
        model.addAttribute("modelList", modelList);
        model.addAttribute("count", modelList.size());
        return fileName;
    }

    /**
     * 確認したファイルを再検証し、全明細を登録する。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @param fileName
     *     確認済みのファイル名
     * @return 明細ごとの登録結果の集計
     * @throws BaseException
     *     確認済みファイルの読込・検証または登録に失敗した場合
     */
    public RegistrationResult complete(Long seqUserId, String fileName) throws BaseException {
        List<HealthInfoCsvUploadModel> modelList = csvUploadService
                .read(healthFileStorageService.open(seqUserId, fileName));
        if (CollectionUtil.isEmpty(modelList)) {
            throw new SystemException(ILLEGAL_ACCESS_ERROR, "session情報が不正です");
        }
        formatCheck(modelList, seqUserId);
        return regist(modelList, seqUserId);
    }

    /**
     * 確認済みファイル名を保持するセッション属性名を返す。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @return セッション属性名
     */
    public String sessionKey(Long seqUserId) {
        return healthFileStorageService.sessionKey(seqUserId);
    }

    /**
     * 登録が完了した一時ファイルを削除する。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @param fileName
     *     確認画面で保存したファイル名
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void remove(Long seqUserId, String fileName) throws BaseException {
        healthFileStorageService.remove(seqUserId, fileName);
    }

    /**
     * 健康情報CSVアップロードモデルリストに不正なデータが含まれていないかチェックを行う
     *
     * @param modelList
     *     健康情報CSVアップロードモデルリスト
     * @param seqUserId
     *     ユーザID
     * @throws BaseException
     *     CSV のユーザIDがログイン中の利用者と一致しないか、入力値が項目の制約に違反している場合
     */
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

    /**
     * 指定されたモデルリストの登録処理を行う
     *
     * @param modelList
     *     健康情報CSVアップロードモデルリスト
     * @param seqUserId
     *     ユーザID
     * @return 登録に成功した行数と失敗した行数
     * @throws BaseException
     *     健康情報登録 API の呼び出しまたは通信ログの処理に失敗した場合
     */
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

    /**
     * 健康情報登録APIの行ごとの応答を集計した一括登録結果。
     *
     * @param successCount
     *     登録に成功した行数
     * @param failureCount
     *     登録に失敗した行数
     * @version 1.0.0
     */
    public record RegistrationResult(int successCount, int failureCount) {

        /**
         * 全件の登録に成功したか判定する。
         *
         * @return 失敗した行がない場合はtrue
         */
        public boolean allSucceeded() {
            return failureCount == 0;
        }
    }
}
