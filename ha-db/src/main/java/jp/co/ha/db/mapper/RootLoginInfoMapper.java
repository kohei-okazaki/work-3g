package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootLoginInfoExample;

/**
 * 管理者ログイン情報の検索・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface RootLoginInfoMapper {

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(RootLoginInfo row);

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<RootLoginInfo> selectByExample(RootLoginInfoExample example);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(RootLoginInfo row);
}
