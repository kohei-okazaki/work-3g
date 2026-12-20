package jp.co.ha.root.contents.auth.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.root.contents.auth.response.SessionApiResponse;
import jp.co.ha.root.contents.auth.service.SessionApiService;

/**
 * 静的な管理画面に認証状態と CSRF トークンを提供する。
 *
 * @version 1.0.0
 */
@RestController
public class SessionApiController {

    /** セッションの検証と応答の生成 */
    private final SessionApiService sessionApiService;

    /**
     * 画面用の応答生成処理を受け取る。
     *
     * @param sessionApiService
     *     セッション情報の取得サービス
     */
    public SessionApiController(SessionApiService sessionApiService) {
        this.sessionApiService = sessionApiService;
    }

    /**
     * ログイン前も更新要求の CSRF トークンを返す。
     *
     * @param authentication
     *     ログイン中の主体。未認証ならnull
     * @param csrf
     *     Spring Security がマスクした CSRF トークン
     * @return 管理画面の初期化に必要な情報
     */
    @GetMapping("/api/root/session")
    public SessionApiResponse session(Authentication authentication, CsrfToken csrf) {
        return sessionApiService.describe(authentication, csrf.getToken());
    }
}
