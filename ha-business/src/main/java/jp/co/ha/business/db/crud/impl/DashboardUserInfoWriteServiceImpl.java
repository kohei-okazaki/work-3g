package jp.co.ha.business.db.crud.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.DashboardUserInfoWriteService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * 利用者の書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserInfoWriteServiceImpl implements DashboardUserInfoWriteService {

    /** ユーザ情報Mapper */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserInfoMapper
     *     ユーザ情報Mapper
     */
    DashboardUserInfoWriteServiceImpl(DashboardUserInfoMapper dashboardUserInfoMapper) {
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(DashboardUserInfo entity) {
        dashboardUserInfoMapper.insert(entity);
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(DashboardUserInfo entity) {
        dashboardUserInfoMapper.updateByPrimaryKey(entity);
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSelectiveById(DashboardUserInfo entity) {
        dashboardUserInfoMapper.updateByPrimaryKeySelective(entity);
    }
}
