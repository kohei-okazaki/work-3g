package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
public class DashboardUserInfoWriteService {

    /** ユーザ情報Mapper */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserInfoMapper
     *     ユーザ情報Mapper
     */
    DashboardUserInfoWriteService(DashboardUserInfoMapper dashboardUserInfoMapper) {
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
    }

    /**
     * ユーザ情報を登録する
     *
     * @param entity
     *     ユーザ情報
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(DashboardUserInfo entity) {
        dashboardUserInfoMapper.insert(entity);
    }

    /**
     * 指定したユーザ情報を更新する
     *
     * @param entity
     *     ユーザ情報
     */
    @Update
    @Transactional(rollbackFor = Exception.class)
    public void update(DashboardUserInfo entity) {
        dashboardUserInfoMapper.updateByPrimaryKey(entity);
    }

    /**
     * 指定したユーザ情報を更新する<br>
     * null項目は更新しない
     *
     * @param entity
     *     ユーザ情報
     */
    @Update
    @Transactional(rollbackFor = Exception.class)
    public void updateSelectiveById(DashboardUserInfo entity) {
        dashboardUserInfoMapper.updateByPrimaryKeySelective(entity);
    }
}
