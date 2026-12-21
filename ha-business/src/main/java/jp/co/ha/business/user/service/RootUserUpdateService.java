package jp.co.ha.business.user.service;

import java.util.List;

import jp.co.ha.business.user.type.RootRoleType;
import jp.co.ha.db.entity.RootLoginInfo;

/**
 * 管理サイトのユーザのログイン情報と権限明細を一括で更新する。
 *
 * @version 1.0.0
 */
public interface RootUserUpdateService {

    /**
     * 対象管理者の存在を確認し、権限とログイン情報を一括で確定する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param changes
     *     変更内容
     * @param roles
     *     編集後の権限
     * @param currentPassword
     *     変更時の本人確認用パスワード
     */
    void update(Long seqLoginId, RootLoginInfo changes, List<RootRoleType> roles,
            String currentPassword);
}
