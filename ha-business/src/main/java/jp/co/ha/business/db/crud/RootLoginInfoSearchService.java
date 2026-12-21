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
     * 管理サイトのログインIDから、権限を含むユーザ情報を取得する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 付与された権限ごとのユーザ情報
     */
    List<CompositeRootUserInfo> findWithRolesById(Long seqLoginId);

}
