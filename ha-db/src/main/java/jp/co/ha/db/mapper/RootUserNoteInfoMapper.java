package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.entity.RootUserNoteInfo;

/**
 * 管理者メモの検索・件数取得・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface RootUserNoteInfoMapper {

    /**
     * 全列を指定して登録し、DBが採番した主キーをrowのseqRootUserNoteInfoIdに書き戻す。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(RootUserNoteInfo row);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(RootUserNoteInfo row);

    /**
     * 未削除のメモを数える。IDがnullなら全件を対象とする。
     *
     * @param seqRootLoginInfoId
     *     管理者サイトユーザログイン情報ID
     * @return 該当件数
     */
    long countActive(@Param("seqRootLoginInfoId") Long seqRootLoginInfoId);

    /**
     * IDで未削除のメモを取得する。
     *
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @return 検索結果。該当しない場合はnull
     */
    RootUserNoteInfo findActiveById(@Param("seqRootUserNoteInfoId") Long seqRootUserNoteInfoId);

    /**
     * 指定した管理者の未削除メモを取得する。
     *
     * @param seqRootLoginInfoId
     *     管理者サイトユーザログイン情報ID
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<RootUserNoteInfo> findActiveByLoginId(
            @Param("seqRootLoginInfoId") Long seqRootLoginInfoId,
            @Param("option") SelectOption option);
}
