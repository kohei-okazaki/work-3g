package jp.co.ha.dashboard.login.auth;

import static jp.co.ha.dashboard.security.MultiSubmitToken.*;
import static jp.co.ha.dashboard.view.DashboardView.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.security.NonAuth;
import jp.co.ha.dashboard.view.DashboardView;

/**
 * ダッシュボードの確認画面ごとのトークン発行・消費と例外時の状態を検証する。
 *
 * @version 1.0.0
 */
public class DashboardAuthInterceptorTest {

    /** 多重送信制御の検証対象 */
    private DashboardAuthInterceptor interceptor;
    /** 同じブラウザーのタブで共有するセッション */
    private MockHttpSession session;
    /** インターセプターに渡す応答 */
    private MockHttpServletResponse response;

    /** テストごとに独立したセッションと画面処理を用意する。 */
    @BeforeEach
    void setUp() {
        interceptor = new DashboardAuthInterceptor();
        session = new MockHttpSession();
        response = new MockHttpServletResponse();
    }

    /**
     * 空のセッション値や、欠落・空・重複・不一致の要求値では確定できない。
     *
     * @throws Exception
     *     画面の準備に失敗した場合
     */
    @Test
    void rejectsInvalidTokensWithoutConsumingValidConfirmation() throws Exception {
        var submit = handler("submit");
        reject(new MockHttpServletRequest(), submit);
        session.setAttribute(TOKEN_NAME + "." + DASHBOARD_USER_REGIST_CONFIRM.name(), "");
        reject(request(""), submit);
        String token = confirm("display", DASHBOARD_USER_REGIST_CONFIRM);
        reject(request(), submit);
        reject(request(""), submit);
        reject(request("wrong"), submit);
        reject(request(token, token), submit);
        var other = request(token);
        other.setSession(new MockHttpSession());
        reject(other, submit);
        assertTrue(interceptor.preHandle(request(token), response, submit));
    }

    /**
     * 別の操作のトークンでは確定できず、閲覧や他の操作でも確認状態は失われない。
     *
     * @throws Exception
     *     画面処理に失敗した場合
     */
    @Test
    void isolatesOperationsAndPreservesUnrelatedRequests() throws Exception {
        assertNotNull(handler("display").getMethodAnnotation(NonAuth.class));
        String token = confirm("display", DASHBOARD_USER_REGIST_CONFIRM);
        String inquiry = confirm("inquiry", INQUIRY_CONFIRM);
        for (Object page : new Object[] { new ResourceHttpRequestHandler(), handler("browse") }) {
            var request = request();
            assertTrue(interceptor.preHandle(request, response, page));
            interceptor.postHandle(request, response, page, null);
            interceptor.afterCompletion(request, response, page, null);
        }
        reject(request(inquiry), handler("submit"));
        reject(request(token), handler("send"));
        assertTrue(interceptor.preHandle(request(token), response, handler("submit")));
        assertTrue(interceptor.preHandle(request(inquiry), response, handler("send")));
    }

    /**
     * 再確認で古いタブを無効化し、入力エラーでは新たな確定を許可しない。
     *
     * @throws Exception
     *     画面処理に失敗した場合
     */
    @Test
    void rejectsStaleConfirmationAndFailedValidation() throws Exception {
        String old = confirm("display", DASHBOARD_USER_REGIST_CONFIRM);
        String current = confirm("display", DASHBOARD_USER_REGIST_CONFIRM);
        assertNotEquals(old, current);
        reject(request(old), handler("submit"));
        assertNull(confirm("display", DASHBOARD_USER_REGIST_INPUT));
        reject(request(current), handler("submit"));
    }

    /**
     * 再ログインで確認状態を破棄した後、処理中だった古い確認が新しいトークンを上書きしない。
     *
     * @throws Exception
     *     確認処理に失敗した場合
     */
    @Test
    void ignoresCompletionOfClearedOperation() throws Exception {
        var previous = request();
        var display = handler("display");
        assertTrue(interceptor.preHandle(previous, response, display));
        reject(request(), display);
        session.removeAttribute(TOKEN_NAME + "." + DASHBOARD_USER_REGIST_CONFIRM.name());
        String current = confirm("display", DASHBOARD_USER_REGIST_CONFIRM);
        var stale = new ModelAndView(DASHBOARD_USER_REGIST_CONFIRM.getName());
        interceptor.postHandle(previous, response, display, stale);
        interceptor.afterCompletion(previous, response, display, null);
        assertTrue(interceptor.preHandle(request(current), response, handler("submit")));
    }

    /**
     * 確定中の再送・再確認と、正常終了後および例外終了後の再送を拒否する。
     *
     * @throws Exception
     *     画面処理に失敗した場合
     */
    @Test
    void consumesBeforeHandlingEvenOnFailure() throws Exception {
        var submit = handler("submit");
        for (Exception failure : new Exception[] { null, new IllegalStateException() }) {
            String token = confirm("display", DASHBOARD_USER_REGIST_CONFIRM);
            var first = request(token);
            assertTrue(interceptor.preHandle(first, response, submit));
            reject(request(token), submit);
            reject(request(), handler("display"));
            if (failure == null) {
                interceptor.postHandle(first, response, submit, new ModelAndView("dashboard-user/regist/complete"));
            }
            interceptor.afterCompletion(first, response, submit, failure);
            reject(request(token), submit);
        }
    }

    /**
     * 確認操作で指定した画面を返し、描画用のトークンを取り出す。
     *
     * @param name
     *     確認メソッド名
     * @param view
     *     入力検証後の画面
     * @return 確認画面のトークン、入力画面ではnull
     * @throws Exception
     *     確認処理に失敗した場合
     */
    private String confirm(String name, DashboardView view) throws Exception {
        var request = request();
        var method = handler(name);
        var result = new ModelAndView(view.getName());
        assertTrue(interceptor.preHandle(request, response, method));
        interceptor.postHandle(request, response, method, result);
        interceptor.afterCompletion(request, response, method, null);
        return (String) result.getModel().get(TOKEN_NAME);
    }

    /**
     * 多重送信エラーで要求を拒否することを検証する。
     *
     * @param request
     *     検証する要求
     * @param method
     *     対象の処理
     */
    private void reject(MockHttpServletRequest request, HandlerMethod method) {
        var error = assertThrows(SystemException.class,
                () -> interceptor.preHandle(request, response, method));
        assertEquals(DashboardErrorCode.MULTI_SUBMIT_ERROR, error.getErrorCode());
    }

    /**
     * 共有セッションに対する新しい要求を作成する。
     *
     * @param values
     *     送信するトークン
     * @return 画面要求
     */
    private MockHttpServletRequest request(String... values) {
        var request = new MockHttpServletRequest();
        request.setSession(session);
        if (values.length > 0) {
            request.addParameter(TOKEN_NAME, values);
        }
        return request;
    }

    /**
     * テスト用の画面処理を取得する。
     *
     * @param name
     *     メソッド名
     * @return 対象ハンドラー
     * @throws NoSuchMethodException
     *     メソッドが見つからない場合
     */
    private HandlerMethod handler(String name) throws NoSuchMethodException {
        return new HandlerMethod(new TokenHandlers(), TokenHandlers.class.getMethod(name));
    }

    /**
     * 公開の登録とログイン後の問い合わせの確認・確定を再現する。
     *
     * @version 1.0.0
     */
    public static class TokenHandlers {

        /** 制御対象外の画面を表示する。 */
        public void browse() {
        }

        /** 新規登録内容を確認する。 */
        @NonAuth
        @MultiSubmitToken(DASHBOARD_USER_REGIST_CONFIRM)
        public void display() {
        }

        /** 新規登録を確定する。 */
        @NonAuth
        @MultiSubmitToken(value = DASHBOARD_USER_REGIST_CONFIRM, check = true)
        public void submit() {
        }

        /** 問い合わせ内容を確認する。 */
        @MultiSubmitToken(INQUIRY_CONFIRM)
        public void inquiry() {
        }

        /** 問い合わせを確定する。 */
        @MultiSubmitToken(value = INQUIRY_CONFIRM, check = true)
        public void send() {
        }
    }
}
