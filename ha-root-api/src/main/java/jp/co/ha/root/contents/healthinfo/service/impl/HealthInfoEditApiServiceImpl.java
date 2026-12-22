package jp.co.ha.root.contents.healthinfo.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.service.HealthRevisionService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;
import jp.co.ha.root.contents.healthinfo.service.HealthInfoEditApiService;

/**
 * 管理 API の編集リクエストの変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoEditApiServiceImpl implements HealthInfoEditApiService {

    /** 健康情報の編集 */
    private final HealthRevisionService healthRevisionService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthRevisionService
     *     健康情報の編集
     */
    public HealthInfoEditApiServiceImpl(HealthRevisionService healthRevisionService) {
        this.healthRevisionService = healthRevisionService;
    }

    @Override
    public boolean edit(Long seqHealthInfoId, HealthInfoEditApiRequest request) throws BaseException {
        return healthRevisionService.revise(seqHealthInfoId, request.getSeqUserId(),
                request.getHeight(), request.getWeight(), current -> new BodyComposition(
                        request.hasBodyFatPercentage() ? request.getBodyFatPercentage() : current.bodyFatPercentage(),
                        request.hasMuscleMass() ? request.getMuscleMass() : current.muscleMass(),
                        request.hasWaistCircumference() ? request.getWaistCircumference() : current.waistCircumference()));
    }
}
