package jp.co.ha.root.contents.healthinfo.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.service.HealthRevisionService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;

/**
 * 管理 API の編集リクエストの変換。
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoEditApiService {

    /** 健康情報の編集 */
    private final HealthRevisionService healthRevisionService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthRevisionService
     *     健康情報の編集
     */
    public HealthInfoEditApiService(HealthRevisionService healthRevisionService) {
        this.healthRevisionService = healthRevisionService;
    }

    /**
     * 編集対象と計測値を引き渡す。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param request
     *     編集内容
     * @return 編集できた場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public boolean edit(Long seqHealthInfoId, HealthInfoEditApiRequest request) throws BaseException {
        return healthRevisionService.revise(seqHealthInfoId, request.getSeqUserId(),
                request.getHeight(), request.getWeight(), current -> new BodyComposition(
                        request.hasBodyFatPercentage() ? request.getBodyFatPercentage() : current.bodyFatPercentage(),
                        request.hasMuscleMass() ? request.getMuscleMass() : current.muscleMass(),
                        request.hasWaistCircumference() ? request.getWaistCircumference() : current.waistCircumference()));
    }
}
