package jp.co.ha.business.db.crud;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.InquiryTypeMt;
import jp.co.ha.db.mapper.InquiryTypeMtMapper;

/**
 * 問い合わせ種別マスタ検索サービス
 * 
 * @version 1.0.0
 */
@Service
public class InquiryTypeMtSearchService {

    /** 問い合わせ種別マスタMapper */
    private final InquiryTypeMtMapper inquiryTypeMtMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiryTypeMtMapper
     *     問い合わせ種別マスタMapper
     */
    InquiryTypeMtSearchService(InquiryTypeMtMapper inquiryTypeMtMapper) {
        this.inquiryTypeMtMapper = inquiryTypeMtMapper;
    }

    /**
     * 問い合わせ種別マスタの一覧を取得する
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return 問い合わせ種別マスタの一覧
     */
    @Select
    @Transactional(readOnly = true)
    public List<InquiryTypeMt> findAll(SelectOption selectOption) {
        return inquiryTypeMtMapper.findActive(selectOption);
    }
}
