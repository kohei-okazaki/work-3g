package jp.co.ha.dashboard.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.thymeleaf.autoconfigure.ThymeleafAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;
import jp.co.ha.business.recovery.service.DashboardUserRecoveryService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;
import jp.co.ha.dashboard.user.controller.UserRecoveryController;
import jp.co.ha.dashboard.user.service.UserRecoveryService;

/**
 * 回復用のセキュリティチェーン、画面のHTML、セッション限定の回復処理を一緒に検証する。
 *
 * @version 1.0.0
 */
public class UserRecoveryWebTest {

    /** コンテキストパス付きの回復ルート */
    private static final String RECOVERY = "/dashboard/accountrecovery";
    /** 実際のテンプレートが出力したCSRFフィールドを抽出する正規表現 */
    private static final Pattern CSRF_INPUT = Pattern
            .compile("name=\"_csrf\" value=\"([^\"]+)\"");
    /** 確認画面から確定処理に送るIDを抽出する正規表現 */
    private static final Pattern CONFIRMATION_INPUT = Pattern
            .compile("name=\"confirmationId\" value=\"([^\"]+)\"");

    /**
     * 正規のリンクでセッションを確立し、確認画面に保存前のパスワードが出ず更新できることを確認する。
     */
    @Test
    void completesOnlyTheServerSideConfirmation() {
        var service = mock(DashboardUserRecoveryService.class);
        var queue = mock(RecoveryMailQueueService.class);
        var grant = new RecoveryGrant(12L, 34L, 0L,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        String testToken = "test-mail-token";
        String testPassword = "TestPassword12-テスト用入力";
        when(queue.allowLinkCheck(anyString())).thenReturn(true);
        when(service.openLink(12L, testToken)).thenReturn(grant);
        when(service.preparePassword(grant, testPassword))
                .thenReturn(
                        new ConfirmedPassword("registered@example.test", "storage-hash"));

        context(service, queue).run(context -> {
            var mvc = mvc(context);
            var session = new MockHttpSession();
            String originalId = session.getId();
            mvc.perform(
                    get(RECOVERY + "/edit/12").contextPath("/dashboard").session(session)
                            .queryParam("token", testToken))
                    .andExpect(status().isSeeOther())
                    .andExpect(redirectedUrl(RECOVERY + "/edit/12"))
                    .andExpect(header().string("Referrer-Policy", "no-referrer"));
            assertNotEquals(originalId, session.getId());

            var edit = mvc
                    .perform(get(RECOVERY + "/edit/12").contextPath("/dashboard")
                            .session(session))
                    .andExpect(status().isOk())
                    .andExpect(header().exists("Cache-Control"))
                    .andReturn();
            String editHtml = html(edit);
            assertTrue(editHtml.contains("action=\"" + RECOVERY + "/confirm/12\""));
            assertFalse(editHtml.contains("name=\"mailAddress\""));

            String mismatch = html(mvc
                    .perform(post(RECOVERY + "/confirm/12").contextPath("/dashboard")
                            .session(session).param("_csrf", field(CSRF_INPUT, editHtml))
                            .param("password", testPassword)
                            .param("confirmPassword", "Different12-テスト用入力"))
                    .andExpect(status().isBadRequest()).andReturn());
            assertTrue(mismatch.contains("パスワードと確認用パスワードが一致しません"));
            assertFalse(mismatch.contains(testPassword));
            verify(service, never()).preparePassword(eq(grant), anyString());

            var confirm = mvc
                    .perform(post(RECOVERY + "/confirm/12").contextPath("/dashboard")
                            .session(session).param("_csrf", field(CSRF_INPUT, editHtml))
                            .param("password", testPassword)
                            .param("confirmPassword", testPassword))
                    .andExpect(status().isOk())
                    .andReturn();
            String confirmHtml = html(confirm);
            assertTrue(confirmHtml.contains("registered@example.test"));
            assertFalse(confirmHtml.contains(testPassword));
            assertFalse(confirmHtml.contains("storage-hash"));
            assertFalse(confirmHtml.contains(testToken));
            assertFalse(confirmHtml.contains("name=\"password\""));

            String confirmationCsrf = field(CSRF_INPUT, confirmHtml);
            String confirmationId = field(CONFIRMATION_INPUT, confirmHtml);
            mvc.perform(post(RECOVERY + "/complete/12").contextPath("/dashboard")
                    .session(session).param("_csrf", confirmationCsrf)
                    .param("confirmationId", "different-confirmation"))
                    .andExpect(status().isForbidden());
            verify(service, never()).resetPassword(any(), anyString());

            mvc.perform(post(RECOVERY + "/complete/12").contextPath("/dashboard")
                    .session(session).param("_csrf", confirmationCsrf)
                    .param("confirmationId", confirmationId)
                    .param("password", "IgnoredField"))
                    .andExpect(status().isSeeOther())
                    .andExpect(redirectedUrl("/dashboard/login"))
                    .andExpect(flash().attribute("isPasswordReset", true));
            assertTrue(session.isInvalid());
            verify(service).resetPassword(grant, "storage-hash");
        });
    }

    /**
     * CSRFがない要求、未照合のセッション、対象が異なる場合に更新や送信を行わないことを確認する。
     */
    @Test
    void rejectsMissingCsrfAndUnverifiedOrDifferentRecoveryTargets() {
        var service = mock(DashboardUserRecoveryService.class);
        var queue = mock(RecoveryMailQueueService.class);
        var grant = new RecoveryGrant(12L, 34L, 1L,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        String testToken = "valid-recovery-link";
        when(queue.allowLinkCheck(anyString())).thenReturn(true);
        when(service.openLink(12L, testToken)).thenReturn(grant);

        context(service, queue).run(context -> {
            var mvc = mvc(context);
            var session = new MockHttpSession();
            mvc.perform(post(RECOVERY + "/sendMail").contextPath("/dashboard")
                    .session(session)
                    .param("mailAddress", "member@example.test"))
                    .andExpect(status().isForbidden())
                    .andExpect(forwardedUrl("/accountrecovery/denied"));
            verifyNoInteractions(queue);

            for (String invalid : List.of("0", "9223372036854775808", "9999999999999999999", "invalid")) {
                mvc.perform(get(RECOVERY + "/edit/" + invalid).contextPath("/dashboard")
                        .session(session).queryParam("token", testToken))
                        .andExpect(status().isForbidden())
                        .andExpect(model().attribute("errorMessage", "再設定を続けられません。パスワード再設定を再申請してください。"))
                        .andExpect(model().attribute("recoveryError", true));
            }
            verifyNoInteractions(queue, service);

            var input = mvc
                    .perform(get(RECOVERY + "/index").contextPath("/dashboard")
                            .session(session))
                    .andExpect(status().isOk()).andReturn();
            mvc.perform(post(RECOVERY + "/complete/12").contextPath("/dashboard")
                    .session(session)
                    .param("_csrf", field(CSRF_INPUT, html(input))))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(service);

            mvc.perform(
                    get(RECOVERY + "/edit/12").contextPath("/dashboard").session(session)
                            .queryParam("token", testToken))
                    .andExpect(status().isSeeOther());
            mvc.perform(
                    get(RECOVERY + "/edit/13").contextPath("/dashboard").session(session))
                    .andExpect(status().isForbidden());
            mvc.perform(get(RECOVERY + "/edit/12").contextPath("/dashboard"))
                    .andExpect(status().isForbidden());
            verify(service).openLink(12L, testToken);
            verifyNoMoreInteractions(service);
        });
    }

    /**
     * メール受付は同じ案内を使い、入力と基盤のエラーで適切なステータスを返すことを確認する。
     */
    @Test
    void givesTheSameReceiptAndKeepsInputErrorsVisible() {
        var service = mock(DashboardUserRecoveryService.class);
        var queue = mock(RecoveryMailQueueService.class);
        doThrow(new DataAccessResourceFailureException("test database failure"))
                .when(queue)
                .requestMail(eq("failure@example.test"), anyString());
        String privateValue = "test-sensitive-error-detail";
        doThrow(new UnsupportedOperationException(privateValue)).when(queue)
                .requestMail(eq("unexpected@example.test"), anyString());

        context(service, queue).run(context -> {
            var mvc = mvc(context);
            var session = new MockHttpSession();
            var input = mvc
                    .perform(get(RECOVERY + "/index").contextPath("/dashboard")
                            .session(session))
                    .andExpect(status().isOk()).andReturn();
            String csrf = field(CSRF_INPUT, html(input));

            String first = html(mvc
                    .perform(post(RECOVERY + "/sendMail").contextPath("/dashboard")
                            .session(session).param("_csrf", csrf)
                            .param("mailAddress", "first@example.test"))
                    .andExpect(status().isOk()).andReturn());
            String second = html(mvc
                    .perform(post(RECOVERY + "/sendMail").contextPath("/dashboard")
                            .session(session).param("_csrf", csrf)
                            .param("mailAddress", "second@example.test"))
                    .andExpect(status().isOk()).andReturn());
            assertEquals(first, second);
            verify(queue).requestMail("first@example.test", "127.0.0.1");
            verify(queue).requestMail("second@example.test", "127.0.0.1");
            assertFalse(first.contains("first@example.test"));
            assertFalse(second.contains("second@example.test"));
            assertTrue(first.contains("入力したメールアドレスが登録されている場合は"));

            String invalid = html(mvc
                    .perform(post(RECOVERY + "/sendMail").contextPath("/dashboard")
                            .session(session).param("_csrf", csrf)
                            .param("mailAddress", "invalid"))
                    .andExpect(status().isBadRequest()).andReturn());
            assertTrue(invalid.contains("userRecoveryMailAddressInputForm"));
            mvc.perform(post(RECOVERY + "/sendMail").contextPath("/dashboard")
                    .session(session).param("_csrf", csrf)
                    .param("mailAddress", "failure@example.test"))
                    .andExpect(status().isServiceUnavailable());
            String unexpected = html(mvc
                    .perform(post(RECOVERY + "/sendMail").contextPath("/dashboard")
                            .session(session).param("_csrf", csrf)
                            .param("mailAddress", "unexpected@example.test"))
                    .andExpect(status().isServiceUnavailable()).andReturn());
            assertFalse(unexpected.contains(privateValue));
            verify(queue, never()).requestMail(eq("invalid"), anyString());
            verifyNoInteractions(service);
        });
    }

    /**
     * 実際のテンプレートとフィルターチェーンを使うための最小限のコンテキストを用意する。
     *
     * @param service
     *     回復サービスのモック
     * @param queue
     *     メール受付のモック
     * @return MVCの構成を持つテスト実行環境
     */
    private WebApplicationContextRunner context(DashboardUserRecoveryService service,
            RecoveryMailQueueService queue) {
        return new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThymeleafAutoConfiguration.class,
                        ServletWebSecurityAutoConfiguration.class))
                .withUserConfiguration(RecoveryWebConfiguration.class,
                        UserRecoveryController.class, UserRecoveryService.class)
                .withInitializer(context -> {
                    context.getBeanFactory().registerSingleton("dashboardUserRecoveryService",
                            service);
                    context.getBeanFactory().registerSingleton("recoveryMailQueueService",
                            queue);
                });
    }

    /**
     * 回復フィルターチェーンを含むMVCテストクライアントを設定する。
     *
     * @param context
     *     Web MVCと回復コントローラーを登録したコンテキスト
     * @return HTTPリクエストに利用するテストクライアント
     */
    private MockMvc mvc(WebApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    /**
     * レンダリング済みHTMLをUTF-8として読み取る。
     *
     * @param result
     *     テンプレートを使用したMVCの応答
     * @return HTML本文
     */
    private String html(MvcResult result) {
        return new String(result.getResponse().getContentAsByteArray(),
                StandardCharsets.UTF_8);
    }

    /**
     * レンダリング済みフォームの非表示フィールドから値を取得する。
     *
     * @param input
     *     取得するフィールドのパターン
     * @param html
     *     フォームを含むHTML本文
     * @return 対応するフィールドの値
     */
    private String field(Pattern input, String html) {
        var matcher = input.matcher(html);
        assertTrue(matcher.find(), () -> "フォームフィールドが見つかりません: " + input);
        return matcher.group(1);
    }

    /**
     * 外部サービスなしで回復専用の設定と実際のテンプレートを組み立てる。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebMvc
    public static class RecoveryWebConfiguration {

        /**
         * ダッシュボードが公開する回復専用のセキュリティ設定を使う。
         *
         * @param http
         *     Spring Securityが供給する設定ビルダー
         * @return 回復URLだけに適用されるチェーン
         * @throws Exception
         *     フィルターチェーンを構成できない場合
         */
        @Bean
        SecurityFilterChain recoveryFilters(HttpSecurity http) throws Exception {
            return new DashboardConfig(null, null, false).recoverySecurityFilterChain(http);
        }
    }
}
