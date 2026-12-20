package jp.co.ha.root.contents.auth.service;

import java.util.List;

import org.springframework.security.core.Authentication;

import jp.co.ha.root.contents.auth.RootSession;
import jp.co.ha.root.contents.auth.response.SessionApiResponse;
import jp.co.ha.root.contents.auth.response.SessionApiResponse.Role;

/**
 * 管理者のセッションの検証と画面用の応答生成を行う。
 *
 * @version 1.0.0
 */
public interface SessionApiService {

    /**
     * 有効なセッションに現在の権限を適用する。
     *
     * @param session
     *     ログイン時の認証主体
     * @return 無効なら空リスト、有効なら割り当て済みの権限
     */
    List<Role> currentRoles(RootSession session);

    /**
     * 認証状態と CSRF トークンから画面用の応答を作成する。
     *
     * @param authentication
     *     現在の認証情報。未認証時はnull
     * @param token
     *     マスク済み CSRF トークン
     * @return 画面用セッション情報
     */
    SessionApiResponse describe(Authentication authentication, String token);
}
