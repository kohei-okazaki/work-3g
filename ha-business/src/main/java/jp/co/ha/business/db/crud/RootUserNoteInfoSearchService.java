package jp.co.ha.business.db.crud;

import java.util.List;
import java.util.Optional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.entity.RootUserNoteInfo;

/**
 * 管理者サイトユーザメモ情報検索サービスインターフェース
 *
 * @version 1.0.0
 */
public interface RootUserNoteInfoSearchService {

    /**
     * 指定した管理者サイトユーザログイン情報IDの管理者サイトユーザメモ情報を検索する
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return 管理者サイトユーザメモ情報リスト
     */
    List<RootUserNoteInfo> findBySeqLoginId(Long seqLoginId, SelectOption selectOption);

    /**
     * 指定したメモユーザ情報IDの管理者サイトユーザメモ情報を検索する
     *
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @return 管理者サイトユーザメモ情報
     */
    Optional<RootUserNoteInfo> findById(Long seqRootUserNoteInfoId);

    /**
     * 指定された管理者サイトユーザログイン情報IDの管理者サイトユーザメモ情報の件数を返す<br>
     * ※NULLを指定した場合、管理者サイトユーザログイン情報IDを指定せず件数を取得
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 管理者サイトユーザメモ情報の件数
     */
    long countBySeqLoginId(Long seqLoginId);

}
