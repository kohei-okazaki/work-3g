package jp.co.ha.dashboard.login.auth;

import static jp.co.ha.business.exception.DashboardErrorCode.MULTI_SUBMIT_ERROR;
import static jp.co.ha.dashboard.security.MultiSubmitToken.TOKEN_NAME;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.WebUtils;

import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.web.interceptor.BaseWebInterceptor;
import jp.co.ha.dashboard.security.MultiSubmitToken;

/**
 * 同じセッションの確認画面ごとに、確認内容の上書きと確定の多重実行を防ぐ。
 *
 * @version 1.0.0
 */
@Component
public class DashboardAuthInterceptor extends BaseWebInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        var operation = method.getMethodAnnotation(MultiSubmitToken.class);
        if (operation == null) {
            return true;
        }

        var session = request.getSession(!operation.check());
        if (session == null) {
            throw new SystemException(MULTI_SUBMIT_ERROR, "不正リクエストエラーです");
        }
        String key = TOKEN_NAME + "." + operation.value().name();
        synchronized (WebUtils.getSessionMutex(session)) {
            Object pending = session.getAttribute(key);
            if (pending instanceof UUID || (operation.check() && !matches(request, pending))) {
                throw new SystemException(MULTI_SUBMIT_ERROR, "不正リクエストエラーです");
            }
            // 業務処理中も同じ画面の再確認によるフォームの差し替えを防ぐ。
            // セッション全体のロックは外部通信やDB更新の前に解放する。
            UUID owner = UUID.randomUUID();
            session.setAttribute(key, owner);
            request.setAttribute(key, owner);
        }
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler, ModelAndView modelAndView) {
        if (!(handler instanceof HandlerMethod method) || modelAndView == null) {
            return;
        }
        var operation = method.getMethodAnnotation(MultiSubmitToken.class);
        if (operation == null || operation.check()
                || !operation.value().getName().equals(modelAndView.getViewName())) {
            return;
        }
        String token = UUID.randomUUID().toString();
        modelAndView.addObject(TOKEN_NAME, token);
        finish(request, operation, token);
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
            Object handler, Exception ex) {
        if (handler instanceof HandlerMethod method) {
            var operation = method.getMethodAnnotation(MultiSubmitToken.class);
            if (operation != null) {
                // 入力エラー・確定・例外時は未消費の状態に戻さない。
                finish(request, operation, null);
            }
        }
    }

    /**
     * 画面から送信されたトークンが一つで、確認時の値と一致するかを検証する。
     *
     * @param request
     *     確定要求
     * @param pending
     *     同じ画面の確認状態
     * @return 未使用のトークンと一致した場合はtrue
     */
    private boolean matches(HttpServletRequest request, Object pending) {
        String[] values = request.getParameterValues(TOKEN_NAME);
        return pending instanceof String token && !token.isBlank()
                && values != null && values.length == 1 && token.equals(values[0]);
    }

    /**
     * 自分が処理中の状態だけを置き換え、再ログインや後続の確認で変更された状態を保護する。
     *
     * @param request
     *     処理中の要求
     * @param operation
     *     対象画面の多重送信制御
     * @param token
     *     確認に成功した場合は次の確定に使う値、状態を破棄する場合はnull
     */
    private void finish(HttpServletRequest request, MultiSubmitToken operation, String token) {
        var session = request.getSession(false);
        if (session == null) {
            return;
        }
        String key = TOKEN_NAME + "." + operation.value().name();
        synchronized (WebUtils.getSessionMutex(session)) {
            if (request.getAttribute(key) instanceof UUID owner && owner.equals(session.getAttribute(key))) {
                session.setAttribute(key, token);
            }
        }
    }
}
