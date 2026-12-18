package jp.co.ha.business.db.crud.read.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.condition.CompositeHealthInfoKey;
import jp.co.ha.db.condition.HealthInfoCountCondition;
import jp.co.ha.db.condition.HealthInfoPeriodCondition;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * 健康情報検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoSearchServiceImpl implements HealthInfoSearchService {

    /** 健康情報Mapper */
    private final HealthInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報Mapper
     */
    HealthInfoSearchServiceImpl(HealthInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<HealthInfo> findBySeqUserIdBetweenHealthInfoRegDate(Long seqUserId,
            LocalDateTime fromHealthInfoRegDate, LocalDateTime toHealthInfoRegDate,
            SelectOption selectOption) {
        if (fromHealthInfoRegDate == null || toHealthInfoRegDate == null) {
            return List.of();
        }
        var period = new HealthInfoPeriodCondition(seqUserId, fromHealthInfoRegDate, toHealthInfoRegDate);
        return mapper.findActiveInPeriod(period, selectOption);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countBySeqUserIdBetweenHealthInfoRegDate(Long seqUserId,
            LocalDateTime fromHealthInfoRegDate, LocalDateTime toHealthInfoRegDate) {
        if (fromHealthInfoRegDate == null || toHealthInfoRegDate == null) {
            return 0L;
        }
        return mapper.countActiveInPeriod(
                new HealthInfoPeriodCondition(seqUserId, fromHealthInfoRegDate, toHealthInfoRegDate));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<HealthInfo> findByHealthInfoIdAndSeqUserId(Long seqHealthInfoId,
            Long seqUserId) {
        return mapper.findActiveByIdAndUser(seqHealthInfoId, seqUserId);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countByHealthInfoIdAndSeqUserId(Long seqHealthInfoId,
            Long seqUserId) {
        return mapper.countActive(new HealthInfoCountCondition(seqHealthInfoId, seqUserId));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<HealthInfo> findBySeqUserId(Long seqUserId,
            SelectOption selectOption) {
        return mapper.findActiveByUserId(seqUserId, selectOption);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<HealthInfo> findLatestBySeqUserId(Long seqUserId) {
        return Optional.ofNullable(mapper.findLatestActiveByUserId(seqUserId));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public CompositeHealthInfo findHealthInfoDetail(Long seqHealthInfoId,
            Long seqUserId) {

        if (seqHealthInfoId == null || seqUserId == null) {
            return null;
        }
        return mapper.findActiveDetail(new CompositeHealthInfoKey(seqHealthInfoId, seqUserId));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeHealthInfo> findHealthInfoDetailList(SelectOption selectOption) {
        return mapper.findActiveDetails(selectOption);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeMonthlyRegData> findMonthly(LocalDateTime from,
            LocalDateTime to) {
        return mapper.selectDailyHealthInfoCounts(from, to);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public HealthInfo findBySeqUserIdAndLowerSeqHealthInfoId(Long seqHealthInfoId,
            Long seqUserId, SelectOption selectOption) {
        return mapper.findPreviousActiveByUserId(seqHealthInfoId, seqUserId, selectOption).stream()
                .findFirst().orElse(null);
    }

}
