package jp.co.ha.business.db.crud.read.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoExample;
import jp.co.ha.db.entity.custom.CompositeHealthInfo;
import jp.co.ha.db.entity.custom.CompositeHealthInfoKey;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.custom.CompositeHealthInfoMapper;
import jp.co.ha.db.mapper.custom.CompositeMonthlyMapper;

/**
 * 健康情報検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoSearchServiceImpl implements HealthInfoSearchService {

    /** 健康情報Mapper */
    private final HealthInfoMapper mapper;
    /** 健康情報とBMI範囲マスタの複合Mapper */
    private final CompositeHealthInfoMapper compositeHealthInfoMapper;
    /** 月ごとの健康情報Mapper */
    private final CompositeMonthlyMapper compositeMonthlyMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報Mapper
     * @param compositeHealthInfoMapper
     *     健康情報とBMI範囲マスタの複合Mapper
     * @param compositeMonthlyMapper
     *     月ごとの健康情報Mapper
     */
    HealthInfoSearchServiceImpl(HealthInfoMapper mapper,
            CompositeHealthInfoMapper compositeHealthInfoMapper,
            CompositeMonthlyMapper compositeMonthlyMapper) {
        this.mapper = mapper;
        this.compositeHealthInfoMapper = compositeHealthInfoMapper;
        this.compositeMonthlyMapper = compositeMonthlyMapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<HealthInfo> findBySeqUserIdBetweenHealthInfoRegDate(Long seqUserId,
            LocalDateTime fromHealthInfoRegDate, LocalDateTime toHealthInfoRegDate,
            SelectOption selectOption) {

        HealthInfoExample example = new HealthInfoExample();
        HealthInfoExample.Criteria criteria = example.createCriteria();

        // ユーザID
        if (seqUserId != null) {
            criteria.andSeqUserIdEqualTo(seqUserId);
        }
        // 健康情報登録日時
        criteria.andHealthInfoRegDateBetween(fromHealthInfoRegDate, toHealthInfoRegDate);
        // 有効な健康情報のみ
        criteria.andDeleteFlagEqualTo(false);
        // ソート処理
        example.setOrderByClause(selectOption.getOrderBy());

        if (selectOption.getPageable() != null) {
            // ページング
            example.setPageable(selectOption.getPageable());
        }

        return mapper.selectByExample(example);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countBySeqUserIdBetweenHealthInfoRegDate(Long seqUserId,
            LocalDateTime fromHealthInfoRegDate, LocalDateTime toHealthInfoRegDate) {

        HealthInfoExample example = new HealthInfoExample();
        HealthInfoExample.Criteria criteria = example.createCriteria();
        // ユーザID
        criteria.andSeqUserIdEqualTo(seqUserId);
        // 健康情報登録日時
        criteria.andHealthInfoRegDateBetween(fromHealthInfoRegDate, toHealthInfoRegDate);
        // 有効な健康情報のみ
        criteria.andDeleteFlagEqualTo(false);

        return mapper.countByExample(example);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<HealthInfo> findByHealthInfoIdAndSeqUserId(Long seqHealthInfoId,
            Long seqUserId) {

        HealthInfoExample example = new HealthInfoExample();
        HealthInfoExample.Criteria criteria = example.createCriteria();
        // 健康情報ID
        criteria.andSeqHealthInfoIdEqualTo(seqHealthInfoId);
        // ユーザID
        criteria.andSeqUserIdEqualTo(seqUserId);
        // 有効な健康情報のみ
        criteria.andDeleteFlagEqualTo(false);

        return mapper.selectByExample(example);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countByHealthInfoIdAndSeqUserId(Long seqHealthInfoId,
            Long seqUserId) {

        HealthInfoExample example = new HealthInfoExample();
        HealthInfoExample.Criteria criteria = example.createCriteria();

        if (seqHealthInfoId != null) {
            // 健康情報ID
            criteria.andSeqHealthInfoIdEqualTo(seqHealthInfoId);
        }
        if (seqUserId != null) {
            // ユーザID
            criteria.andSeqUserIdEqualTo(seqUserId);
        }
        // 有効な健康情報のみ
        criteria.andDeleteFlagEqualTo(false);

        return mapper.countByExample(example);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<HealthInfo> findBySeqUserId(Long seqUserId,
            SelectOption selectOption) {

        HealthInfoExample example = new HealthInfoExample();
        HealthInfoExample.Criteria criteria = example.createCriteria();
        // ユーザID
        criteria.andSeqUserIdEqualTo(seqUserId);
        // 有効な健康情報のみ
        criteria.andDeleteFlagEqualTo(false);
        // ソート処理
        example.setOrderByClause(selectOption.getOrderBy());
        // 検索上限数
        example.setLimit(selectOption.getLimit());

        return mapper.selectByExample(example);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<HealthInfo> findLatestBySeqUserId(Long seqUserId) {

        HealthInfoExample example = new HealthInfoExample();
        example.createCriteria()
                .andSeqUserIdEqualTo(seqUserId)
                .andDeleteFlagEqualTo(false);
        example.setOrderByClause("SEQ_HEALTH_INFO_ID DESC");
        example.setLimit(1);

        return mapper.selectByExample(example).stream().findFirst();
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public CompositeHealthInfo findHealthInfoDetail(Long seqHealthInfoId,
            Long seqUserId) {

        CompositeHealthInfoKey key = new CompositeHealthInfoKey();
        key.setSeqHealthInfoId(seqHealthInfoId);
        key.setSeqUserId(seqUserId);

        return compositeHealthInfoMapper.selectByPrimaryKey(key);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeHealthInfo> findHealthInfoDetailList(SelectOption selectOption) {

        HealthInfoExample example = new HealthInfoExample();
        example.setOrderByClause(selectOption.getOrderBy());
        example.setPageable(selectOption.getPageable());

        return compositeHealthInfoMapper.selectAll(example);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeMonthlyRegData> findMonthly(LocalDateTime from,
            LocalDateTime to) {
        return compositeMonthlyMapper.selectByHealthInfoRegDate(from, to);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public HealthInfo findBySeqUserIdAndLowerSeqHealthInfoId(Long seqHealthInfoId,
            Long seqUserId, SelectOption selectOption) {

        HealthInfoExample example = new HealthInfoExample();
        HealthInfoExample.Criteria criteria = example.createCriteria();

        // 健康情報ID
        criteria.andSeqHealthInfoIdLessThan(seqHealthInfoId);
        // ユーザID
        criteria.andSeqUserIdEqualTo(seqUserId);
        // 有効な健康情報のみ
        criteria.andDeleteFlagEqualTo(false);
        // ソート処理
        example.setOrderByClause(selectOption.getOrderBy());
        // 検索上限数
        example.setLimit(selectOption.getLimit());

        List<HealthInfo> list = mapper.selectByExample(example);
        return CollectionUtil.isEmpty(list) ? null : list.getFirst();
    }

}
