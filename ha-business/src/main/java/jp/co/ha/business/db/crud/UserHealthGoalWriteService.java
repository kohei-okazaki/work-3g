package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.UserHealthGoalMapper;

/**
 * 利用者の健康目標の書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class UserHealthGoalWriteService {

    /** ユーザ健康目標情報Mapper */
    private final UserHealthGoalMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     ユーザ健康目標情報Mapper
     */
    UserHealthGoalWriteService(UserHealthGoalMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * ユーザ情報を登録する
     *
     * @param entity
     *     ユーザ情報
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(UserHealthGoal entity) {
        mapper.insert(entity);
    }

    /**
     * ユーザ健康目標情報を論理削除する
     *
     * @param entity
     *     ユーザ健康目標情報
     */
    @Update
    @Transactional(rollbackFor = Exception.class)
    public void updateDeleteFlag(UserHealthGoal entity) {
        entity.setDeleteFlag(true);
        mapper.updateByPrimaryKey(entity);
    }
}
