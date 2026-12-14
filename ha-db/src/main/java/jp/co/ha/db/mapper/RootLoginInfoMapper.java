package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.session.RowBounds;

import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootLoginInfoExample;
import jp.co.ha.db.entity.RootLoginInfoKey;

/**
 * 管理者ログイン情報の検索と更新を行う。
 *
 * @version 1.0.0
 */
public interface RootLoginInfoMapper {

    /**
     * 条件に合う行を数える。
     *
     * @param example
     *     対象行の条件
     * @return 該当件数
     */
    long countByExample(RootLoginInfoExample example);

    /**
     * 条件に合う行を物理削除する。
     *
     * @param example
     *     対象行の条件
     * @return 削除件数
     */
    int deleteByExample(RootLoginInfoExample example);

    /**
     * 主キーで指定した行を物理削除する。
     *
     * @param key
     *     対象行の主キー
     * @return 削除件数
     */
    int deleteByPrimaryKey(RootLoginInfoKey key);

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(RootLoginInfo row);

    /**
     * 値が設定された列だけを指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insertSelective(RootLoginInfo row);

    /**
     * 条件に合う行を指定範囲で取得する。
     *
     * @param example
     *     対象行の条件
     * @param rowBounds
     *     開始位置と取得件数
     * @return 指定範囲の検索結果
     */
    List<RootLoginInfo> selectByExampleWithRowbounds(RootLoginInfoExample example,
            RowBounds rowBounds);

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<RootLoginInfo> selectByExample(RootLoginInfoExample example);

    /**
     * 主キーで一件取得する。
     *
     * @param key
     *     対象行の主キー
     * @return 該当する行。存在しない場合はnull
     */
    RootLoginInfo selectByPrimaryKey(RootLoginInfoKey key);

    /**
     * 条件に合う行のうち指定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @param example
     *     対象行の条件
     * @return 更新件数
     */
    int updateByExampleSelective(@Param("row") RootLoginInfo row,
            @Param("example") RootLoginInfoExample example);

    /**
     * 条件に合う行を全列更新する。
     *
     * @param row
     *     更新後の値
     * @param example
     *     対象行の条件
     * @return 更新件数
     */
    int updateByExample(@Param("row") RootLoginInfo row,
            @Param("example") RootLoginInfoExample example);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(RootLoginInfo row);

    /**
     * 主キーで指定した行の主キー以外の列を更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKey(RootLoginInfo row);
}
