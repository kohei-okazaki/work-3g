package jp.co.ha.business.db.crud.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.InquiryManagementWriteService;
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
public class InquiryManagementWriteServiceImpl
        implements InquiryManagementWriteService {

    /** 問い合わせ管理情報Mapper */
    private final InquiryManagementMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     問い合わせ管理情報Mapper
     */
    InquiryManagementWriteServiceImpl(InquiryManagementMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(InquiryManagement entity) {
        mapper.insert(entity);
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatusById(InquiryManagement entity) {
        mapper.updateByPrimaryKeySelective(entity);
    }
}
