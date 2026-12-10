package jp.co.ha.business.db.crud.create.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.create.UserCreateService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.mapper.UserMapper;

/**
 * ユーザ情報作成サービスインターフェース実装クラス
 *
 * @version 1.0.0
 */
@Service
public class UserCreateServiceImpl implements UserCreateService {

    /** ユーザ情報Mapper */
    private final UserMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     ユーザ情報Mapper
     */
    UserCreateServiceImpl(UserMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(User entity) {
        mapper.insert(entity);
    }

}
