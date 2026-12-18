package jp.co.ha.business.db.crud.read.impl;

import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.component.InquiryComponent.Status;
import jp.co.ha.business.db.crud.read.InquiryManagementSelectService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.custom.CompositeInquiry;
import jp.co.ha.db.mapper.InquiryManagementMapper;

/**
 * 問い合わせ管理情報検索サービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class InquiryManagementSelectServiceImpl
        implements InquiryManagementSelectService {

    /** 問い合わせ管理情報Mapper */
    private final InquiryManagementMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     問い合わせ管理情報Mapper
     */
    InquiryManagementSelectServiceImpl(InquiryManagementMapper mapper) {
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeInquiry> findAll(SelectOption selectOption) {
        return mapper.findActiveDetails(selectOption);
    }

    @Override
    public long count() {
        return this.count(null);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long count(Long seqInquiryMngId) {
        return mapper.countActive(seqInquiryMngId);
    }

    @Override
    public boolean isExistBySeqInquiryMngId(Long seqInquiryMngId) {
        return this.count(seqInquiryMngId) > 0;

    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countByStatusList(Status... statuses) {
        if (statuses == null) {
            return count();
        }
        return mapper.countActiveByStatuses(Arrays.stream(statuses).map(Status::getValue).toList());
    }

}
