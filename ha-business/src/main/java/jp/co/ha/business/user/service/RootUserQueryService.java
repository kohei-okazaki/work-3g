package jp.co.ha.business.user.service;

import java.util.List;
import java.util.Optional;

import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;

/**
 * 管理サイトのユーザのログイン情報と付与済みの権限を照会する。
 *
 * @version 1.0.0
 */
public interface RootUserQueryService {

    /**
     * 認証可能な管理者を取得する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 認証対象
     */
    Optional<RootLoginInfo> findById(Long seqLoginId);

    /**
     * 権限を含む管理者情報を取得する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 権限別の管理者情報
     */
    List<CompositeRootUserInfo> findWithRolesById(Long seqLoginId);
}
