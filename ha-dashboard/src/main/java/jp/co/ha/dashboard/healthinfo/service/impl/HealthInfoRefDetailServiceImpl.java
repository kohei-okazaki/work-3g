package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;

import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.business.dto.HealthInfoRefDetailDto;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoRefDetailService;
import jp.co.ha.db.entity.custom.CompositeHealthInfo;

/**
 * 健康情報詳細サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoRefDetailServiceImpl implements HealthInfoRefDetailService {

    /** 健康情報 ID と利用者 ID を条件に健康情報の詳細を取得するサービス */
    private final HealthInfoSearchService healthInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoSearchService
     *     健康情報 ID と利用者 ID を条件に健康情報の詳細を取得するサービス
     */
    public HealthInfoRefDetailServiceImpl(HealthInfoSearchService healthInfoSearchService) {
        this.healthInfoSearchService = healthInfoSearchService;
    }

    @Override
    public Optional<HealthInfoRefDetailDto> getHealthInfoRefDetailDto(
            HealthInfoRefDetailDto dto) {

        // 健康情報を検索
        CompositeHealthInfo healthInfo = healthInfoSearchService
                .findHealthInfoDetail(dto.getSeqHealthInfoId(), dto.getSeqUserId());
        if (healthInfo == null) {
            return Optional.empty();
        }

        HealthInfoRefDetailDto detailDto = new HealthInfoRefDetailDto();
        BeanUtil.copy(healthInfo, detailDto, (src, dest) -> {
            CompositeHealthInfo srcEntity = (CompositeHealthInfo) src;
            HealthInfoRefDetailDto destDto = (HealthInfoRefDetailDto) dest;

            // 健康情報作成日時
            destDto.setHealthInfoRegDate(DateTimeUtil.toString(
                    srcEntity.getHealthInfoRegDate(), YYYYMMDDHHMMSS));
        });
        return Optional.ofNullable(detailDto);
    }

}
