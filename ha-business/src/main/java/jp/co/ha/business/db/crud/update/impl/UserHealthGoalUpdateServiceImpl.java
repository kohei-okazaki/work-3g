package jp.co.ha.business.db.crud.update.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.update.UserHealthGoalUpdateService;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.UserHealthGoalMapper;

/**
 * ユーザ健康目標情報更新サービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class UserHealthGoalUpdateServiceImpl implements UserHealthGoalUpdateService {

    /** ユーザ健康目標情報Mapper */
    private final UserHealthGoalMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     ユーザ健康目標情報Mapper
     */
    UserHealthGoalUpdateServiceImpl(UserHealthGoalMapper mapper) {
        this.mapper = mapper;
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDeleteFlag(UserHealthGoal entity) {
        entity.setDeleteFlag(true);
        mapper.updateByPrimaryKey(entity);
    }

}
