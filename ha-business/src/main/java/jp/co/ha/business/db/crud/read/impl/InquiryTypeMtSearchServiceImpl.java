package jp.co.ha.business.db.crud.read.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.InquiryTypeMtSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.InquiryTypeMt;
import jp.co.ha.db.entity.InquiryTypeMtExample;
import jp.co.ha.db.mapper.InquiryTypeMtMapper;

/**
 * 問い合わせ種別マスタ検索サービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class InquiryTypeMtSearchServiceImpl implements InquiryTypeMtSearchService {

    /** 問い合わせ種別マスタMapper */
    private final InquiryTypeMtMapper inquiryTypeMtMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiryTypeMtMapper
     *     問い合わせ種別マスタMapper
     */
    InquiryTypeMtSearchServiceImpl(InquiryTypeMtMapper inquiryTypeMtMapper) {
        this.inquiryTypeMtMapper = inquiryTypeMtMapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<InquiryTypeMt> findAll(SelectOption selectOption) {

        InquiryTypeMtExample example = new InquiryTypeMtExample();
        example.createCriteria().andDeleteFlagEqualTo(false);
        example.setOrderByClause(selectOption.getOrderBy());

        return inquiryTypeMtMapper.selectByExample(example);
    }
}
