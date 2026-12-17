package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserNoteInfoExample;

/**
 * 管理者メモの検索・件数取得・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface RootUserNoteInfoMapper {

    /**
     * 条件に合う行を数える。
     *
     * @param example
     *     対象行の条件
     * @return 該当件数
     */
    long countByExample(RootUserNoteInfoExample example);

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(RootUserNoteInfo row);

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<RootUserNoteInfo> selectByExample(RootUserNoteInfoExample example);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(RootUserNoteInfo row);
}
