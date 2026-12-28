package jp.co.ha.business.db.crud;

import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.mapper.InquiryManagementMapper;

/**
 * 問い合わせ管理情報検索サービス
 * 
 * @version 1.0.0
 */
@Service
public class InquiryManagementSelectService {

    /** 問い合わせ管理情報Mapper */
    private final InquiryManagementMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     問い合わせ管理情報Mapper
     */
    InquiryManagementSelectService(InquiryManagementMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 問い合わせ管理情報を全件検索する
     *
     * @param selectOption
     *     検索オプション
     * @return 問い合わせ管理情報
     */
    @Select
    @Transactional(readOnly = true)
    public List<CompositeInquiry> findAll(SelectOption selectOption) {
        return mapper.findActiveDetails(selectOption);
    }

    /**
     * 問い合わせ管理情報の件数を返す
     *
     * @return 件数
     */
    public long count() {
        return this.count(null);
    }

    /**
     * 問い合わせ管理情報の件数を返す
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @return 件数
     */
    @Select
    @Transactional(readOnly = true)
    public long count(Long seqInquiryMngId) {
        return mapper.countActive(seqInquiryMngId);
    }

    /**
     * 指定した問い合わせIDが存在するか判定する
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @return 判定結果
     */
    public boolean isExistBySeqInquiryMngId(Long seqInquiryMngId) {
        return this.count(seqInquiryMngId) > 0;

    }

    /**
     * 指定した問い合わせステータスの件数を返す
     *
     * @param statuses
     *     問い合わせステータスリスト
     * @return ステータスの件数
     */
    @Select
    @Transactional(readOnly = true)
    public long countByStatusList(String... statuses) {
        if (statuses == null) {
            return count();
        }
        return mapper.countActiveByStatuses(Arrays.asList(statuses));
    }

}
