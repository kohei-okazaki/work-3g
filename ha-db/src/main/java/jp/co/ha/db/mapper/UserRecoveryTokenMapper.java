package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.UserRecoveryToken;
import jp.co.ha.db.entity.UserRecoveryTokenExample;

/**
 * ユーザ回復トークンの検索・登録を行う。
 *
 * @version 1.0.0
 */
public interface UserRecoveryTokenMapper {

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(UserRecoveryToken row);

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<UserRecoveryToken> selectByExample(UserRecoveryTokenExample example);
}
