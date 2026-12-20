package jp.co.ha.business.db.crud;

import java.util.List;
import java.util.Optional;

import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;

/**
 * 管理者サイトユーザログイン情報検索サービスインターフェース
 *
 * @version 1.0.0
 */
public interface RootLoginInfoSearchService {

    /**
     * 指定した管理者サイトユーザログイン情報IDから管理者サイトユーザログイン情報を検索する
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 未削除の管理者ログイン情報。一致する情報がなければ空
     */
    Optional<RootLoginInfo> findById(Long seqLoginId);

    /**
     * 指定した管理者サイトユーザログイン情報IDから管理者サイト複合ユーザ情報の一覧を検索する
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 管理者サイト複合ユーザ情報の一覧
     */
    List<CompositeRootUserInfo> findCompositeUserById(Long seqLoginId);

}
