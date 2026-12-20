package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;

/**
 * 管理者ログイン情報の検索・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface RootLoginInfoMapper {

    /**
     * 全列を指定して登録し、DBが採番した主キーをrowのseqRootLoginInfoIdに書き戻す。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(RootLoginInfo row);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(RootLoginInfo row);

    /**
     * IDで未削除の管理者を取得する。
     *
     * @param seqRootLoginInfoId
     *     管理者サイトユーザログイン情報ID
     * @return 検索結果。該当しない場合はnull
     */
    RootLoginInfo findActiveById(@Param("seqRootLoginInfoId") Long seqRootLoginInfoId);

    /**
     * 管理者サイトユーザログイン情報IDに紐づく管理者サイト複合ユーザ情報の一覧を検索する
     *
     * @param seqRootLoginInfoId
     *     管理者サイトユーザログイン情報ID
     * @return 管理者サイト複合ユーザ情報
     */
    List<CompositeRootUserInfo> findActiveWithRoles(Long seqRootLoginInfoId);
}
