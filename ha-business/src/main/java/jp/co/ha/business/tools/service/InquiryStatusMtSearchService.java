package jp.co.ha.business.tools.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.mapper.InquiryStatusMtMapper;

/**
 * 問い合わせステータスマスタ検索サービス
 * 
 * @version 1.0.0
 */
@Service
public class InquiryStatusMtSearchService {

    /** 問い合わせステータスマスタMapper */
    private final InquiryStatusMtMapper inquiryStatusMtMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiryStatusMtMapper
     *     問い合わせステータスマスタMapper
     */
    public InquiryStatusMtSearchService(InquiryStatusMtMapper inquiryStatusMtMapper) {
        this.inquiryStatusMtMapper = inquiryStatusMtMapper;
    }

    /**
     * 問い合わせステータスマスタの一覧を取得する
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return 問い合わせステータスマスタの一覧
     */
    @Select
    @Transactional(readOnly = true)
    public List<InquiryStatusMt> findAll(SelectOption selectOption) {
        return inquiryStatusMtMapper.findActive(selectOption);
    }

}
