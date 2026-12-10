package jp.co.ha.business.db.crud.read.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.InquiryStatusMtSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.InquiryStatusMtExample;
import jp.co.ha.db.mapper.InquiryStatusMtMapper;

/**
 * 問い合わせステータスマスタ検索サービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class InquiryStatusMtSearchServiceImpl implements InquiryStatusMtSearchService {

    /** 問い合わせステータスマスタMapper */
    private final InquiryStatusMtMapper inquiryStatusMtMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiryStatusMtMapper
     *     問い合わせステータスマスタMapper
     */
    InquiryStatusMtSearchServiceImpl(InquiryStatusMtMapper inquiryStatusMtMapper) {
        this.inquiryStatusMtMapper = inquiryStatusMtMapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<InquiryStatusMt> findAll(SelectOption selectOption) {

        InquiryStatusMtExample example = new InquiryStatusMtExample();
        example.createCriteria().andDeleteFlagEqualTo(false);
        example.setOrderByClause(selectOption.getOrderBy());

        return inquiryStatusMtMapper.selectByExample(example);
    }

}
