package jp.co.ha.db.mapper.custom;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.UserExample;
import jp.co.ha.db.entity.custom.CompositeUser;

/**
 * 以下のユーザ関連テーブル情報の複合Mapper
 * <ul>
 * <li>user</li>
 * <li>health_info_file_setting</li>
 * <li>user_health_goal</li>
 * </ul>
 *
 * @version 1.0.0
 */
public interface CompositeUserMapper {

    /**
     * ユーザ情報と健康情報ファイル設定の複合Entityを返す
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ情報と健康情報ファイル設定の複合Entity
     */
    CompositeUser selectByPrimaryKey(@Param("seqUserId") Long seqUserId);

    /**
     * ユーザ情報と健康情報ファイル設定の複合Entityのリストを返す
     *
     * @param example
     *     対象ユーザを絞り込む検索条件
     * @return ユーザ情報と健康情報ファイル設定の複合Entityのリスト
     */
    List<CompositeUser> selectAll(UserExample example);

    /**
     * ページングされたユーザ情報リストを検索する
     *
     * @return ユーザ情報リスト
     */
    List<CompositeUser> selectAnalysisTarget();

}
