package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthinfo.service.HealthSubmissionService;
import jp.co.ha.business.healthinfo.validator.HealthSubmissionValidator;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.common.validator.ValidateErrorResult;
import jp.co.ha.common.validator.ValidateErrorResult.ValidateError;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvUploadModel;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoFileRegistService;

/**
 * 健康情報ファイル入力画面サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoFileRegistServiceImpl implements HealthInfoFileRegistService {

    /** 健康情報の登録依頼 */
    private final HealthSubmissionService submission;
    /** CSV の形式検証 */
    private final BeanValidator validator;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param submission
     *     健康情報の登録依頼
     * @param validator
     *     CSV の形式検証
     */
    public HealthInfoFileRegistServiceImpl(HealthSubmissionService submission,
            BeanValidator validator) {
        this.submission = submission;
        this.validator = validator;
    }

    @Override
    public void formatCheck(List<HealthInfoCsvUploadModel> modelList, Long seqUserId)
            throws BaseException {

        for (int i = 0; i < modelList.size(); i++) {
            HealthInfoCsvUploadModel model = modelList.get(i);
            ValidateErrorResult result = validator.validate(model);

            HealthSubmissionValidator.verifyRow(model.getSeqUserId(), seqUserId, i + 1);
            if (result.hasError()) {
                ValidateError error = result.getFirst();
                throw new BusinessException(ILLEGAL_ACCESS_ERROR,
                        ++i + "行目のファイルフォーマットが不正です " + error.message());
            }
        }
    }

    @Override
    public RegistrationResult regist(List<HealthInfoCsvUploadModel> modelList, Long seqUserId)
            throws BaseException {
        int successCount = submission.submitAll(() -> toRequestList(modelList), seqUserId);
        return new RegistrationResult(successCount, modelList.size() - successCount);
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

            return request;
        }).collect(Collectors.toList());
    }

}
