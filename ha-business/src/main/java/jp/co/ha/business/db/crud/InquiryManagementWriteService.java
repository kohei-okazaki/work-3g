package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.mapper.InquiryManagementMapper;

/**
 * 問い合わせ管理情報の書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class InquiryManagementWriteService {

    /** 問い合わせ管理情報Mapper */
    private final InquiryManagementMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     問い合わせ管理情報Mapper
     */
    InquiryManagementWriteService(InquiryManagementMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 問い合わせ管理情報を登録する
     *
     * @param entity
     *     問い合わせ管理情報
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(InquiryManagement entity) {
        mapper.insert(entity);
    }

    /**
     * 問い合わせ管理情報のステータスを更新する
     *
     * @param entity
     *     問い合わせ管理情報
     */
    @Update
    @Transactional(rollbackFor = Exception.class)
    public void updateStatusById(InquiryManagement entity) {
        mapper.updateByPrimaryKeySelective(entity);
    }
}
