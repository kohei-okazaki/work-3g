package jp.co.ha.business.db.crud.read.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.UserHealthGoalSelectService;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.UserHealthGoalMapper;

/**
 * ユーザ健康目標情報サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class UserHealthGoalSelectServiceImpl implements UserHealthGoalSelectService {

    /** ユーザ健康目標情報Mapper */
    private final UserHealthGoalMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     ユーザ健康目標情報Mapper
     */
    UserHealthGoalSelectServiceImpl(UserHealthGoalMapper mapper) {
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<UserHealthGoal> findEnableById(Long seqUserId) {
        return Optional.ofNullable(mapper.findActiveByUserId(seqUserId));
    }

}
