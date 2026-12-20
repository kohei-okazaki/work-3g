package jp.co.ha.business.db.crud.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.UserWriteService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.mapper.UserMapper;

/**
 * 利用者の書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class UserWriteServiceImpl implements UserWriteService {

    /** ユーザ情報Mapper */
    private final UserMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     ユーザ情報Mapper
     */
    UserWriteServiceImpl(UserMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(User entity) {
        mapper.insert(entity);
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(User entity) {
        mapper.updateByPrimaryKey(entity);
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateById(User entity) {
        mapper.updateByPrimaryKeySelective(entity);
    }
}
