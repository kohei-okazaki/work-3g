package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;

import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.dto.HealthInfoRefDetailDto;
import jp.co.ha.business.healthinfo.service.HealthHistoryService;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoRefDetailService;
import jp.co.ha.db.dto.CompositeHealthInfo;

/**
 * 健康情報詳細サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoRefDetailServiceImpl implements HealthInfoRefDetailService {

    /** 健康情報IDとユーザIDを条件に健康情報の詳細を取得するサービス */
    private final HealthHistoryService healthHistoryService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthHistoryService
     *     健康情報IDとユーザIDを条件に健康情報の詳細を取得するサービス
     */
    HealthInfoRefDetailServiceImpl(HealthHistoryService healthHistoryService) {
        this.healthHistoryService = healthHistoryService;
    }

    @Override
    public Optional<HealthInfoRefDetailDto> getHealthInfoRefDetailDto(
            HealthInfoRefDetailDto dto) {

        // 健康情報を検索
        CompositeHealthInfo healthInfo = healthHistoryService
                .detail(dto.getSeqHealthInfoId(), dto.getSeqUserId());
        if (healthInfo == null) {
            return Optional.empty();
        }

        HealthInfoRefDetailDto detailDto = new HealthInfoRefDetailDto();
        BeanUtil.copy(healthInfo, detailDto, (src, dest) -> {
            CompositeHealthInfo srcEntity = (CompositeHealthInfo) src;
            HealthInfoRefDetailDto destDto = (HealthInfoRefDetailDto) dest;

            // 健康情報作成日時
            destDto.setHealthInfoRegDate(DateTimeUtil.toString(
                    srcEntity.healthInfoRegDate(), YYYYMMDDHHMMSS));
        });
        detailDto.setBodyFatMass(BodyComposition.fatMass(healthInfo.weight(), healthInfo.bodyFatPercentage()));
        detailDto.setLeanBodyMass(BodyComposition.leanMass(healthInfo.weight(), healthInfo.bodyFatPercentage()));
        return Optional.ofNullable(detailDto);
    }

}
