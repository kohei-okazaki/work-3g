package jp.co.ha.business.healthinfo.service.impl;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.HealthInfoFileSettingSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthinfo.service.HealthHistoryService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 本人の健康情報の照会、件数と出力対象の確認の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthHistoryServiceImpl implements HealthHistoryService {

    /** 健康情報検索 */
    private final HealthInfoSearchService records;
    /** 利用者の出力設定 */
    private final HealthInfoFileSettingSearchService settings;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param records
     *     健康情報検索
     * @param settings
     *     利用者の出力設定
     */
    public HealthHistoryServiceImpl(HealthInfoSearchService records,
            HealthInfoFileSettingSearchService settings) {
        this.records = records;
        this.settings = settings;
    }

    @Override
    public Optional<HealthInfo> latest(Long id) {
        return records.findLatestBySeqUserId(id);
    }

    @Override
    public HealthInfoFileSetting settings(Long id) {
        return settings.findById(id).get();
    }

    @Override
    public CompositeHealthInfo detail(Long recordId, Long id) {
        return records.findHealthInfoDetail(recordId, id);
    }

    @Override
    public List<HealthInfo> forDownload(Long recordId, Long id) throws BaseException {
        List<HealthInfo> list = records.findByHealthInfoIdAndSeqUserId(recordId, id);
        if (CollectionUtil.isEmpty(list)) {
            throw new BusinessException(ILLEGAL_ACCESS_ERROR, "session情報が不正です");
        }
        return list;
    }

    @Override
    public List<HealthInfo> find(HealthInfoReferenceDto dto, Long id, SelectOption option) {
        if (dto.getSeqHealthInfoId() != null) {
            return records.findByHealthInfoIdAndSeqUserId(dto.getSeqHealthInfoId(), id);
        }
        return records.findBySeqUserIdBetweenHealthInfoRegDate(id,
                DateTimeUtil.getStartDay(dto.getFromHealthInfoRegDate()), end(dto), option);
    }

    @Override
    public long count(HealthInfoReferenceDto dto, Long id) {
        if (dto.getSeqHealthInfoId() != null) {
            return records.countByHealthInfoIdAndSeqUserId(dto.getSeqHealthInfoId(), id);
        }
        return records.countBySeqUserIdBetweenHealthInfoRegDate(id,
                DateTimeUtil.getStartDay(dto.getFromHealthInfoRegDate()), end(dto));
    }

    /**
     * 単日指定では開始日の終端を使用する。
     *
     * @param dto
     *     検索条件
     * @return 検索期間の終端
     */
    private LocalDateTime end(HealthInfoReferenceDto dto) {
        LocalDate end = CommonFlag.TRUE.is(dto.getHealthInfoRegDateSelectFlag())
                ? dto.getFromHealthInfoRegDate() : dto.getToHealthInfoRegDate();
        return DateTimeUtil.getEndDay(end);
    }
}
