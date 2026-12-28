package jp.co.ha.business.db.crud;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.UserHealthGoalMapper;

/**
 * ユーザ健康目標情報サービス
 *
 * @version 1.0.0
 */
@Service
public class UserHealthGoalSelectService {

    /** ユーザ健康目標情報Mapper */
    private final UserHealthGoalMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     ユーザ健康目標情報Mapper
     */
    UserHealthGoalSelectService(UserHealthGoalMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 有効なユーザ健康目標情報を検索する<br>
     * <ul>
     * <li>seq_user_id = 引数値</li>
     * <li>delete_flag = false</li>
     * </ul>
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ健康目標情報
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<UserHealthGoal> findEnableById(Long seqUserId) {
        return Optional.ofNullable(mapper.findActiveBySeqUserId(seqUserId));
    }

}
