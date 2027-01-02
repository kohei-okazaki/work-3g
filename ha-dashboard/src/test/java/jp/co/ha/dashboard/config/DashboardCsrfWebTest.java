package jp.co.ha.dashboard.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Pattern;

import jakarta.servlet.RequestDispatcher;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.aihealth.service.AiHealthAggregationService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisHistoryService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService;
import jp.co.ha.business.aihealth.service.AiHealthConsentService;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.DashboardUserResponse;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.healthinfo.service.HealthSubmissionService;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.dto.DashboardUserPassword;
import jp.co.ha.business.user.dto.PendingDashboardUserRegistration;
import jp.co.ha.business.user.service.DashboardAuthenticationAttemptService;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.dashboard.DashboardMySqlTest;
import jp.co.ha.dashboard.breathingcapacity.form.BreathingCapacityForm;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoFileRegistService;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoMailService;
import jp.co.ha.dashboard.login.auth.DashboardAuthInterceptor;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 実際の画面とセキュリティチェーンで、CSRF検証と業務処理の境界を確認する。
 *
 * @version 1.0.0
 */
@DashboardMySqlTest
public class DashboardCsrfWebTest {

    /** Thymeleafが各POSTフォームに追加するトークンの抽出条件 */
    private static final Pattern CSRF_INPUT = Pattern
            .compile("name=\"_csrf\" value=\"([^\"]+)\"");

    /** 発行したキーを健康情報APIと同じ処理で照合する。 */
    @Autowired
    private HealthApiAccessService healthApiAccessService;
    /** 送信要求が実行確認付きPOSTに限られることを検査する */
    @MockitoBean
    private AiHealthAnalysisService aiHealthAnalysisService;
    /** スタブ履歴の入力照合に使う本人の統計 */
    @Autowired
    private AiHealthAggregationService aiHealthAggregationService;
    /** 同意版と定期設定 */
    @Autowired
    private AiHealthConsentService aiHealthConsentService;
    /** TOPの分析欄だけが障害になった場合を再現する */
    @MockitoSpyBean
    private AiHealthAnalysisHistoryService aiHealthAnalysisHistoryService;
    /** 専用DBでの発行結果と失効を確認する。 */
    @Autowired
    private JdbcTemplate jdbc;
    /** 本番と共通のログイン用パスワード保存処理 */
    @Autowired
    private PasswordEncoder passwordEncoder;
    /** フォーム認証の接続元と集計障害時の挙動を検証する。 */
    @MockitoSpyBean
    private DashboardAuthenticationAttemptService dashboardAuthenticationAttemptService;
    /** 登録申請先へのコード送信を捕捉する。 */
    @MockitoBean
    private AwsSesComponent ses;
    /** 認証と一般利用者登録・更新の呼び出し先 */
    @MockitoBean
    private DashboardUserService dashboardUserService;
    /** ログイン時と保護画面で照合する回復バージョンの取得先 */
    @MockitoBean
    private DashboardUserRecoverySearchService dashboardUserRecoverySearchService;
    /** 予期しない画面エラーでも外部のチャンネルへ通知しないための代替送信先 */
    @Autowired
    private SlackApiComponent slack;
    /** 問い合わせの保存・メール送信先 */
    @MockitoBean
    private InquiryManagementService inquiryManagementService;
    /** 健康情報の登録先 */
    @MockitoBean
    private HealthSubmissionService healthSubmissionService;
    /** 登録完了メールの送信先 */
    @MockitoBean
    private HealthInfoMailService healthInfoMailService;
    /** 一時保存と一括登録を実行する前の入力検証を確認する。 */
    @MockitoSpyBean
    private HealthInfoFileRegistService healthInfoFileRegistService;
    /** CSVの一時保存先 */
    @MockitoBean
    private AwsS3Component s3;
    /** 本番と同じフィルターを経由する画面テスト用クライアント */
    private MockMvc mvc;
    /** 同じブラウザーからの連続操作を再現するセッション */
    private MockHttpSession session;

    /**
     * 画面の描画と送信を同じセキュリティ設定で行う。
     *
     * @param context
     *     ダッシュボードのWebコンテキスト
     */
    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        // 例外ハンドラーが実際のチャンネルに送信できる構成では画面操作を開始しない。
        assertTrue(mockingDetails(slack).isMock(),
                "Slack通知のモックが未設定です");
        session = new MockHttpSession(context.getServletContext());
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain",
                        FilterChainProxy.class))
                .build();
    }

    /**
     * TLS 終端後も通常・回復画面の CSRF とセッション認証を維持し、外部 URL を固定する。
     *
     * @param context
     *     ダッシュボードの Web コンテキスト
     * @throws Exception
     *     認証または画面の描画に失敗した場合
     */
    @Test
    void preservesHttpsAfterTermination(@Autowired WebApplicationContext context) throws Exception {
        String host = "dashboard.example.test";
        String origin = "https://" + host;
        String hsts = "Strict-Transport-Security";
        var filter = DashboardConfig.albRequestFilter(host, new String[] { "10.0.1.0/24" });
        var security = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
        var direct = MockMvcBuilders.webAppContextSetup(context).addFilters(filter, security).build();
        direct.perform(get("/healthz")).andExpect(status().isOk()).andExpect(content().string(""))
                .andExpect(header().doesNotExist(hsts)).andExpect(header().doesNotExist("Location"));
        direct.perform(get("/login")).andExpect(status().isBadRequest());
        mvc.perform(get("/login").secure(true).header("X-Forwarded-Proto", "https"))
                .andExpect(header().doesNotExist(hsts));

        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filter, security)
                .defaultRequest(get("/").header("Host", host).header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Port", "443").header("X-Forwarded-For", "192.0.2.9, 192.0.2.10")
                        .with(request -> {
                            request.setRemoteAddr("10.0.1.5");
                            request.setServerName(host);
                            return request;
                        }))
                .build();
        mvc.perform(get("/accountrecovery/index")).andExpect(status().isOk())
                .andExpect(header().string(hsts, "max-age=86400"));
        mvc.perform(post("/login").session(session)).andExpect(status().isForbidden());
        login(origin);
        verify(dashboardAuthenticationAttemptService).reserveLogin("member@example.test", "192.0.2.10");
        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(redirectedUrl(origin + "/login?isLogout=true"))
                .andExpect(header().string(hsts, "max-age=86400"))
                .andExpect(cookie().secure("JSESSIONID", true)).andExpect(cookie().maxAge("JSESSIONID", 0));
        assertTrue(session.isInvalid());
        mvc.perform(get("/top")).andExpect(redirectedUrl(origin + "/login"));
    }

    /** エラー画面のHTTPステータスだけでは判別できない予期せぬ通知要求を検出する。 */
    @AfterEach
    void verifiesNoSlackNotification() {
        verifyNoInteractions(slack);
    }

    /**
     * 全公開画面から共通UIの入口だけを参照し、コンテキストパス配下で取得できることを確認する。
     *
     * @param path
     *     公開画面のパス
     * @throws Exception
     *     画面の取得または生成資材の読み込みに失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "/login", "/accountregist/input", "/accountrecovery/index" })
    void servesBundledAssets(String path) throws Exception {
        String name = "ui";
        String prefix = "/dashboard";
        var response = mvc.perform(get(prefix + path).contextPath(prefix))
                .andExpect(status().isOk()).andReturn().getResponse();
        var html = Jsoup.parse(response.getContentAsString(StandardCharsets.UTF_8));
        var manifest = new ClassPathResource("META-INF/dashboard/manifest.json");
        var entry = JsonMapper.builder().build().readTree(manifest.getContentAsByteArray())
                .required("frontend/entries/" + name + ".ts");
        String script = entry.required("file").asString();
        String style = entry.required("css").required(0).asString();
        assertEquals(1, html.select("script[type=module]").size());
        assertEquals(1, html.select("link[href^=/dashboard/static/assets/]").size());
        assertTrue(html.select("link[href*=bootstrap], [href*=/assets/common-]").isEmpty());
        assertEquals(prefix + "/" + script, html.select("script[type=module]").attr("src"));
        assertEquals(prefix + "/" + style, html.select("link[href^=/dashboard/static/assets/]").attr("href"));
        assertTrue(html.select("[src$=/common/forms.js], [href$=/css/mobile.css]").isEmpty());
        for (String file : new String[] { script, style }) {
            assertTrue(file.matches("static/assets/" + name + "-[\\w-]+\\.(js|css)"));
            mvc.perform(get(prefix + "/" + file).contextPath(prefix))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(new ClassPathResource(file).getContentAsByteArray()));
        }
        mvc.perform(get(prefix + "/static/META-INF/dashboard/manifest.json").contextPath(prefix))
                .andExpect(status().isNotFound());
    }

    /**
     * サーブレットのエラー応答にも例外の詳細や元のURLを出力しない。
     *
     * @param format
     *     ブラウザーが要求する応答形式
     * @param context
     *     アプリケーションと同じセキュリティチェーンを取得するコンテキスト
     * @throws Exception
     *     エラー応答の取得に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { MediaType.TEXT_HTML_VALUE, MediaType.APPLICATION_JSON_VALUE })
    void hidesServletErrorDetails(String format, @Autowired WebApplicationContext context) throws Exception {
        // コンテナと同じく初回のヘッダーフィルターを通過した後でエラー属性を設定する。
        var client = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", FilterChainProxy.class),
                        (request, response, chain) -> {
                            request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 500);
                            request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/internal-path");
                            request.setAttribute(RequestDispatcher.ERROR_MESSAGE, "internal-detail");
                            request.setAttribute(RequestDispatcher.ERROR_EXCEPTION,
                                    new IllegalStateException("internal-detail"));
                            chain.doFilter(request, response);
                        })
                .build();
        var response = client.perform(get("/error").accept(format))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(format))
                .andReturn().getResponse();
        assertTrue(response.getHeader("Cache-Control").contains("no-store"));
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertFalse(body.contains("internal-detail"));
        assertFalse(body.contains("internal-path"));
        assertFalse(body.contains("IllegalStateException"));
    }

    /**
     * ログイン済みで公開画面を開いたときも、説明本文とトークン付きログアウトを利用できる。
     *
     * @throws Exception
     *     ログインまたは画面要求に失敗した場合
     */
    @Test
    void rendersSignedInNavigation() throws Exception {
        login();
        var response = mvc.perform(get("/login").session(session))
                .andExpect(status().isOk()).andReturn().getResponse();
        var html = Jsoup.parse(response.getContentAsString(StandardCharsets.UTF_8));
        assertEquals(1, html.select("form[action=/logout][method=post] input[name=_csrf]").size());
        assertEquals(3, html.select("dialog#bmi, dialog#standardWeight, dialog#baseMetabolism").size());
        assertEquals(1, html.select("#menu a[href=/healthinforeference/index]").size());
        assertTrue(html.select("link[href*=bootstrap], script[src*=jquery]").isEmpty());
    }

    /**
     * 公開URLでもトークンの欠落・不正を認証やユーザ登録より先に拒否する。
     *
     * @throws Exception
     *     画面要求に失敗した場合
     */
    @Test
    void rejectsUnverifiedPublicPosts() throws Exception {
        mvc.perform(get("/login").session(session)).andExpect(status().isOk());
        for (String path : new String[] { "/login", "/accountregist/confirm",
                "/accountregist/complete" }) {
            rejectPosts(path);
        }
        verifyNoInteractions(dashboardUserService, dashboardUserRecoverySearchService);
    }

    /**
     * 両チェーンが有効なときも、回復専用の拒否画面とリファラー制御が優先される。
     *
     * @throws Exception
     *     回復画面の要求に失敗した場合
     */
    @Test
    void keepsRecoveryDenialAndReferrerPolicy() throws Exception {
        mvc.perform(post("/accountrecovery/sendMail").session(session).param("_csrf",
                "invalid"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(forwardedUrl("/accountrecovery/denied"));
    }

    /**
     * 非同期送信でも実際のフォームから取得したCSRFトークンをヘッダーで照合する。
     *
     * @throws Exception
     *     登録画面の表示・送信に失敗した場合
     */
    @Test
    void validatesCsrfHeaderForAsyncRequests() throws Exception {
        var input = mvc.perform(get("/accountregist/input").session(session)).andReturn();
        String path = "/accountregist/confirm";
        mvc.perform(post(path).session(session).header("X-CSRF-TOKEN", "invalid"))
                .andExpect(status().isForbidden());
        mvc.perform(post(path).session(session).header("X-CSRF-TOKEN", token(input, path)))
                .andExpect(status().isOk()).andExpect(model().hasErrors())
                .andExpect(view().name("dashboard-user/regist/input"));
        verify(dashboardUserService, never()).register(any());
    }

    /**
     * パスワードが異なる場合は確認用の欄にだけエラーを表示し、登録情報を保存しない。
     *
     * @param output
     *     確認処理中のコンソール出力
     * @throws Exception
     *     登録画面の操作に失敗した場合
     */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void rejectsMismatchedRegistrationPasswords(CapturedOutput output) throws Exception {
        var input = mvc.perform(get("/accountregist/input").session(session)).andReturn();
        String path = "/accountregist/confirm";
        var result = mvc.perform(post(path).session(session).param("_csrf", token(input, path))
                .param("mailAddress", "new@example.test").param("password", "Example123-テスト用入力")
                .param("confirmPassword", "example123-テスト用入力").param("birthDate", "2000-01-01")
                .param("genderType", "0").param("goalWeight", "60"))
                .andExpect(view().name("dashboard-user/regist/input"))
                .andExpect(model().attributeHasFieldErrors("userRegistForm", "confirmPassword"))
                .andExpect(model().errorCount(1)).andReturn();

        String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        var page = Jsoup.parse(html);
        assertEquals("パスワードと確認用パスワードが一致しません。",
                page.select("#confirmPassword-error").text());
        assertEquals("new@example.test", page.select("#mailAddress").val());
        for (String value : new String[] { "Example123-テスト用入力", "example123-テスト用入力" }) {
            assertFalse(html.contains(value));
            assertFalse(output.getAll().contains(value));
        }
        assertNull(session.getAttribute("userRegistForm"));
        verifyNoInteractions(dashboardUserService);
    }

    /**
     * 未ログインの登録フォームでもトークンをログに残さず確認・確定できる。
     *
     * @param output
     *     登録処理中のコンソール出力
     * @throws Exception
     *     登録画面の操作に失敗した場合
     */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void acceptsRegistrationForms(CapturedOutput output) throws Exception {
        when(ses.sendRegistrationCode(anyString(), anyString()))
                .thenReturn(AwsSesComponent.RecoveryDeliveryResult.ACCEPTED);
        var prepared = DashboardUserPassword.registration("Example123-テスト用入力", passwordEncoder);
        when(dashboardUserService.prepareRegistrationPassword("Example123-テスト用入力")).thenReturn(prepared);
        var input = mvc.perform(get("/accountregist/input").session(session))
                .andExpect(status().isOk()).andReturn();
        String csrf = token(input, "/accountregist/confirm");
        var confirm = mvc.perform(post("/accountregist/confirm").session(session)
                .param("_csrf", csrf)
                .param("mailAddress", "new@example.test").param("password", "Example123-テスト用入力")
                .param("confirmPassword", "Example123-テスト用入力").param("birthDate", "2000-01-01")
                .param("genderType", "0").param("goalWeight", "60"))
                .andExpect(view().name("dashboard-user/regist/confirm")).andReturn();
        assertFalse(confirm.getResponse().getContentAsString().contains("Example123-テスト用入力"));
        assertInstanceOf(PendingDashboardUserRegistration.class, session.getAttribute("userRegistForm"));
        var code = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(ses).sendRegistrationCode(eq("new@example.test"), code.capture());
        verify(dashboardUserService, never()).existsByMailAddress(anyString());
        assertFalse(confirm.getResponse().getContentAsString().contains(code.getValue()));
        mvc.perform(post("/accountregist/complete").session(session)
                .param("verificationCode", code.getValue())
                .param(MultiSubmitToken.TOKEN_NAME, submissionToken(confirm))
                .param("password", "Changed123").param("confirmPassword", "Different123")
                .param("_csrf", token(confirm, "/accountregist/complete")))
                .andExpect(view().name("dashboard-user/regist/complete"));
        assertFalse(output.getAll().contains(code.getValue()));
        assertNull(session.getAttribute("userRegistForm"));
        verify(dashboardUserService).register(argThat(dto -> dto.getPassword() == prepared));
        assertFalse(output.getAll().contains(csrf));
        assertFalse(output.getAll().contains("Example123-テスト用入力"));
    }

    /**
     * 申請と異なるコードを一度送った時点で以前の申請を使用できなくする。
     *
     * @throws Exception
     *     画面要求に失敗した場合
     */
    @Test
    void consumesInvalidRegistrationCodeWithoutWriting() throws Exception {
        when(ses.sendRegistrationCode(anyString(), anyString()))
                .thenReturn(AwsSesComponent.RecoveryDeliveryResult.ACCEPTED);
        var input = mvc.perform(get("/accountregist/input").session(session)).andReturn();
        var confirm = mvc.perform(post("/accountregist/confirm").session(session)
                .param("_csrf", token(input, "/accountregist/confirm"))
                .param("mailAddress", "invalid-code@example.test").param("password", "Example123-テスト用入力")
                .param("confirmPassword", "Example123-テスト用入力").param("birthDate", "2000-01-01")
                .param("genderType", "0").param("goalWeight", "60"))
                .andExpect(view().name("dashboard-user/regist/confirm")).andReturn();
        var code = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(ses).sendRegistrationCode(eq("invalid-code@example.test"), code.capture());
        String wrong = code.getValue().equals("00000000") ? "00000001" : "00000000";
        mvc.perform(post("/accountregist/complete").session(session)
                .param(MultiSubmitToken.TOKEN_NAME, submissionToken(confirm))
                .param("verificationCode", wrong)
                .param("_csrf", token(confirm, "/accountregist/complete")))
                .andExpect(view().name("dashboard-user/regist/input"))
                .andExpect(model().attributeExists("errorMessage"));
        assertNull(session.getAttribute("userRegistForm"));
        assertNull(session.getAttribute("multiSubmitToken.DASHBOARD_USER_REGIST_CONFIRM"));
        verify(dashboardUserService, never()).existsByMailAddress(anyString());
        verify(dashboardUserService, never()).register(any());
    }

    /**
     * 本人確認・一度だけの表示・再発行・失効を実際の認証フィルターと専用DBで確認する。
     *
     * @throws Exception
     *     認証または画面操作が失敗した場合
     */
    @Test
    @Transactional
    void managesOnlyAuthenticatedUsersKey() throws Exception {
        login();
        String password = "Example123-テスト用入力";
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE, RECOVERY_VERSION)
                VALUES (42, ?, 'fixture-42', '2099-01-01', NOW(), NOW(), 3),
                       (43, ?, 'fixture-43', '2099-01-01', NOW(), NOW(), 3)
                """, passwordEncoder.encode(password), passwordEncoder.encode(password));
        assertFalse(changeKey("issue", "wrong").getModelAndView().getModel().containsKey("issuedKey"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM HEALTH_API_KEY", Integer.class));

        when(dashboardUserService.findApiUsableById(42L)).thenReturn(Optional.of(new DashboardUserInfo()));
        var first = changeKey("issue", password);
        String key = (String) first.getModelAndView().getModel().get("issuedKey");
        assertTrue(key.matches("[0-9a-f]{64}"));
        healthApiAccessService.checkApiUse(42L, key, false);
        assertThrows(ApiException.class, () -> healthApiAccessService.checkWorkoutUse(42L, key));
        assertTrue(first.getResponse().getContentAsString().contains(key));
        assertFalse(java.util.Collections.list(session.getAttributeNames()).stream()
                .anyMatch(name -> key.equals(session.getAttribute(name))));
        assertEquals(42L, jdbc.queryForObject("SELECT SEQ_USER_ID FROM HEALTH_API_KEY", Long.class));
        String digest = jdbc.queryForObject("SELECT LOWER(HEX(KEY_DIGEST)) FROM HEALTH_API_KEY", String.class);
        assertFalse(key.equals(digest));
        assertThrows(ApiException.class, () -> healthApiAccessService.checkNutritionUse(42L, key));
        var second = changeKey("issueWithWorkout", password);
        assertFalse(second.getResponse().getContentAsString().contains(key));
        String replacement = (String) second.getModelAndView().getModel().get("issuedKey");
        assertFalse(key.equals(replacement));
        assertThrows(ApiException.class, () -> healthApiAccessService.checkApiUse(42L, key, true));
        healthApiAccessService.checkApiUse(42L, replacement, true);
        healthApiAccessService.checkWorkoutUse(42L, replacement);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM HEALTH_API_KEY", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM HEALTH_API_KEY WHERE HEX(KEY_DIGEST) = ?",
                Integer.class, digest.toUpperCase(java.util.Locale.ROOT)));
        assertThrows(ApiException.class, () -> healthApiAccessService.checkNutritionUse(42L, replacement));
        changeKey("revoke", "wrong");
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM HEALTH_API_KEY", Integer.class));
        changeKey("revoke", password);
        assertThrows(ApiException.class, () -> healthApiAccessService.checkApiUse(42L, replacement, false));
        var nutrition = changeKey("issueWithNutrition", password);
        String foodKey = (String) nutrition.getModelAndView().getModel().get("issuedKey");
        healthApiAccessService.checkNutritionUse(42L, foodKey);
        assertThrows(ApiException.class, () -> healthApiAccessService.checkWorkoutUse(42L, foodKey));
        var both = changeKey("issueWithWorkoutAndNutrition", password);
        String bothKey = (String) both.getModelAndView().getModel().get("issuedKey");
        assertThrows(ApiException.class, () -> healthApiAccessService.checkNutritionUse(42L, foodKey));
        healthApiAccessService.checkNutritionUse(42L, bothKey);
        healthApiAccessService.checkWorkoutUse(42L, bothKey);
        changeKey("revoke", password);
        assertThrows(ApiException.class, () -> healthApiAccessService.checkNutritionUse(42L, bothKey));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM HEALTH_API_KEY", Integer.class));
    }

    /**
     * 通常の認証・CSRF と専用 MySQL を使って運動の一連の操作と所有者制限を検証する。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    @Transactional
    void managesWorkouts() throws Exception {
        mvc.perform(get("/workouts")).andExpect(status().is3xxRedirection());
        login();
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE, RECOVERY_VERSION)
                VALUES (42, 'fixture', 'fixture-42', '2099-01-01', NOW(), NOW(), 3),
                       (43, 'fixture', 'fixture-43', '2099-01-01', NOW(), NOW(), 3)
                """);
        jdbc.update("INSERT INTO WORKOUT (SEQ_USER_ID, WORKOUT_DATE) VALUES (43, CURRENT_DATE)");
        long other = jdbc.queryForObject("SELECT SEQ_WORKOUT_ID FROM WORKOUT WHERE SEQ_USER_ID = 43", Long.class);
        jdbc.update("""
                INSERT INTO WORKOUT_EXERCISE (SEQ_WORKOUT_ID, EXERCISE_NO, SEQ_EXERCISE_ID, DURATION_MINUTES)
                VALUES (?, 1, 11, 16)
                """, other);
        mvc.perform(get("/workouts").session(session)).andExpect(view().name("workout/history"));
        mvc.perform(get("/workouts/analysis").session(session)).andExpect(view().name("workout/analysis"));
        mvc.perform(get("/workouts/training").session(session)).andExpect(view().name("workout/input"));
        mvc.perform(get("/workouts/previous").session(session).param("exerciseId", "11"))
                .andExpect(content().json("{}"));
        String key = mvc.perform(post("/workouts/exercises").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"水泳","category":"CARDIO","record_type":"DISTANCE"}
                        """)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String body = """
                {"date":"2025-12-28","memo":"<script>","exercises":[
                 {"exercise_id":1,"minutes":20,"sets":[{"weight_kg":60,"repetitions":5,"rest_seconds":60},
                     {"weight_kg":50,"repetitions":8}]},
                 {"exercise_id":%s,"minutes":10,"distance_km":0.5,"calories":75,"calorie_source":"MEASURED"}]}
                """.formatted(key);
        mvc.perform(post("/workouts").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON).content(body.replace(":20", ":0")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
        String id = mvc.perform(post("/workouts").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/workouts").session(session).param("exerciseId", key))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("水泳")));
        mvc.perform(get("/workouts/" + id).session(session)).andExpect(view().name("workout/detail"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("&lt;script&gt;")));
        mvc.perform(get("/workouts/input").session(session).param("editId", id))
                .andExpect(model().attribute("date", LocalDate.of(2025, 12, 28)));
        mvc.perform(get("/workouts/input").session(session).param("copyId", id))
                .andExpect(model().attributeExists("initial"));
        mvc.perform(get("/workouts/previous").session(session).param("exerciseId", "1"))
                .andExpect(jsonPath("$.exercises.length()").value(1))
                .andExpect(jsonPath("$.exercises[0].sets[1].repetitions").value(8));
        mvc.perform(get("/workouts/analysis").session(session).param("from", "2025-12-01")
                .param("to", "2025-12-31").param("exerciseId", "1"))
                .andExpect(view().name("workout/analysis")).andExpect(model().attributeExists("selected"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("700.00")));
        mvc.perform(get("/workouts/" + other).session(session).accept(MediaType.TEXT_HTML))
                .andExpect(status().isBadRequest()).andExpect(view().name("workout/invalid"));
        mvc.perform(get("/workouts/analysis").session(session).param("from", "invalid").accept(MediaType.TEXT_HTML))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/workouts").param("editId", String.valueOf(other)).session(session).with(csrf())
                .accept(MediaType.APPLICATION_JSON).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/workouts/" + other + "/delete").session(session).with(csrf()).accept(MediaType.TEXT_HTML))
                .andExpect(status().isBadRequest());
        assertEquals(16, jdbc.queryForObject("SELECT DURATION_MINUTES FROM WORKOUT_EXERCISE WHERE SEQ_WORKOUT_ID = ?",
                Integer.class, other));
        mvc.perform(post("/workouts").session(session).with(csrf()).param("editId", id)
                .contentType(MediaType.APPLICATION_JSON).content(body.replace(":20", ":35")))
                .andExpect(content().string(id));
        assertEquals(35, jdbc.queryForObject("SELECT DURATION_MINUTES FROM WORKOUT_EXERCISE "
                + "WHERE SEQ_WORKOUT_ID = ? AND EXERCISE_NO = 1", Integer.class, id));
        mvc.perform(post("/workouts/" + id + "/delete").session(session).with(csrf()))
                .andExpect(redirectedUrl("/workouts"));
        mvc.perform(get("/workouts/" + id).session(session).accept(MediaType.TEXT_HTML))
                .andExpect(status().isBadRequest());
    }

    /**
     * 保護画面のPOSTをコントローラーや登録処理に到達させず拒否する。
     *
     * @throws Exception
     *     ログインまたは画面要求に失敗した場合
     */
    @Test
    void rejectsUnverifiedProtectedPosts() throws Exception {
        login();
        for (String path : new String[] { "/accountsetting/confirm",
                "/workouts", "/workouts/exercises", "/workouts/1/delete",
                "/accountsetting/complete", "/accountsetting/api-key",
                "/healthinfo/confirm", "/healthinfo/complete", "/inquiry/confirm",
                "/inquiry/complete",
                "/caloriecalc/index", "/breathingcapacity/index" }) {
            rejectPosts(path);
        }
        verifyNoInteractions(healthSubmissionService, healthInfoMailService, inquiryManagementService);
        verify(dashboardUserService, never()).updateSettings(any());
    }

    /**
     * 設定の変更と削除は本人に限定し、確定後はどちらもログアウトする。
     *
     * @param delete
     *     本人が削除を選択した場合はtrue
     * @throws Exception
     *     設定の変更に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void acceptsDashboardUserSettings(boolean delete) throws Exception {
        login();
        var settings = new CompositeUser();
        settings.setSeqUserId(42L);
        settings.setMailAddress("member@example.test");
        settings.setBirthDate(LocalDate.of(2000, 1, 1));
        settings.setGoalWeight(BigDecimal.valueOf(60));
        settings.setPasswordExpire(LocalDate.of(2099, 1, 1));
        assertThrows(NoSuchMethodException.class, () -> settings.getClass().getMethod("getApiKey"));
        settings.setDeleteFlag(false);
        settings.setHeaderFlag(false);
        settings.setFooterFlag(false);
        settings.setMaskFlag(false);
        settings.setEnclosureCharFlag(false);
        when(dashboardUserService.findWithSettingsById(42L)).thenReturn(Optional.of(settings));
        when(dashboardUserService.preparePasswordChange(42L, "old", "Example123-テスト用入力"))
                .thenReturn(DashboardUserPassword.change(42L, passwordEncoder.encode("old"), "old",
                        "Example123-テスト用入力", passwordEncoder));
        var input = mvc.perform(get("/accountsetting/input").session(session))
                .andExpect(status().isOk()).andReturn();
        session.setAttribute("userSettingForm", new DashboardUserDto());
        var rejected = mvc.perform(post("/accountsetting/confirm").session(session)
                .param("_csrf", token(input, "/accountsetting/confirm"))
                .param("currentPassword", "wrong-current-value")
                .param("password", "Example123-テスト用入力"))
                .andExpect(view().name("dashboard-user/setting/input"))
                .andExpect(model().attributeHasFieldErrors("userSettingForm", "currentPassword")).andReturn();
        assertNull(session.getAttribute("userSettingForm"));
        String html = rejected.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(html.contains("wrong-current-value"));
        assertFalse(html.contains("Example123-テスト用入力"));
        mvc.perform(post("/accountsetting/confirm").session(session)
                .param("_csrf", token(input, "/accountsetting/confirm"))
                .param("currentPassword", "old").param("password", "Example123-テスト用入力")
                .param("goalBodyFatPercentage", "0").param("goalMuscleMass", "60.001")
                .param("goalWaistCircumference", "1000"))
                .andExpect(view().name("dashboard-user/setting/input"))
                .andExpect(model().attributeHasFieldErrors("userSettingForm", "compositionValid",
                        "goalBodyFatPercentage", "goalMuscleMass", "goalWaistCircumference"));
        assertNull(session.getAttribute("userSettingForm"));
        verify(dashboardUserService, never()).updateSettings(any());
        var confirm = mvc.perform(post("/accountsetting/confirm").session(session)
                .param("_csrf", token(input, "/accountsetting/confirm"))
                .param("password", "Example123-テスト用入力")
                .param("currentPassword", "old")
                .param("deleteFlag", delete ? "1" : "0")
                .param("seqUserId", "43").param("apiKey", "unexpected")
                .param("passwordExpire", "2098-01-01"))
                .andExpect(view().name("dashboard-user/setting/confirm")).andReturn();
        mvc.perform(post("/accountsetting/complete").session(session)
                .param(MultiSubmitToken.TOKEN_NAME, submissionToken(confirm))
                .param("_csrf", token(confirm, "/accountsetting/complete"))
                .param("seqUserId", "43"))
                .andExpect(redirectedUrl(delete ? "/login" : "/login?updated=true"))
                .andExpect(unauthenticated())
                .andExpect(result -> assertNull(result.getRequest().getSession(false)));
        assertTrue(session.isInvalid());
        verify(dashboardUserService).updateSettings(
                argThat(dto -> Long.valueOf(42L).equals(dto.getSeqUserId())
                        && dto.getDeleteFlag() == delete
                        && java.util.Arrays.stream(dto.getClass().getMethods()).noneMatch(m -> m.getName().equals("getApiKey"))
                        && dto.getPasswordExpire() == null));
    }

    /**
     * 健康情報の入力・確認画面のトークンで登録と通知まで進める。
     *
     * @throws Exception
     *     健康情報の登録に失敗した場合
     */
    @Test
    void acceptsHealthRegistration() throws Exception {
        login();
        var response = new HealthInfoRegistApiResponse();
        response.setResultType(ResultType.SUCCESS);
        response.setDashboardUserResponse(new DashboardUserResponse(42L));
        response.setHealthInfo(new HealthInfoRegistApiResponse.HealthInfo());
        when(healthSubmissionService.submit(any(), eq(42L))).thenReturn(response);
        var input = mvc.perform(get("/healthinfo/input").session(session))
                .andExpect(status().isOk()).andReturn();
        var confirm = mvc.perform(post("/healthinfo/confirm").session(session)
                .param("_csrf", token(input, "/healthinfo/confirm"))
                .param("height", "170").param("weight", "65")
                .param("seqUserId", "43").param("seqHealthInfoId", "777")
                .param("bmi", "90"))
                .andExpect(view().name("healthinfo/confirm")).andReturn();
        var saved = (HealthInfoForm) session.getAttribute("healthInfoForm");
        assertNull(saved.getSeqHealthInfoId());
        assertNull(saved.getBmi());
        mvc.perform(post("/healthinfo/complete").session(session)
                .param(MultiSubmitToken.TOKEN_NAME, submissionToken(confirm))
                .param("_csrf", token(confirm, "/healthinfo/complete")))
                .andExpect(view().name("healthinfo/complete"));
        verify(healthInfoMailService).sendHealthInfoMail(response);
    }

    /**
     * 表示用IDが認証本人と異なる場合は登録前にセッションを破棄する。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    void rejectsMismatchedSessionBeforeRegistration() throws Exception {
        login();
        var input = mvc.perform(get("/healthinfo/input").session(session)).andReturn();
        session.setAttribute("seqUserId", 43L);
        mvc.perform(post("/healthinfo/confirm").session(session)
                .param("_csrf", token(input, "/healthinfo/confirm"))
                .param("height", "170").param("weight", "65"))
                .andExpect(redirectedUrl("/login"));
        assertTrue(session.isInvalid());
        verifyNoInteractions(healthSubmissionService, healthInfoMailService,
                healthInfoFileRegistService, s3);
        verify(dashboardUserService, never()).updateSettings(any());
    }

    /**
     * 実DBの本人の詳細だけを表示し、他人と存在しないIDには同じ応答を返す。
     *
     * @throws Exception
     *     詳細画面の表示に失敗した場合
     */
    @Test
    @Transactional
    @Sql("/fixtures/dashboard-ownership.sql")
    void limitsDetailToAuthenticatedOwner() throws Exception {
        login();
        String path = "/healthinforeference/detail";
        mvc.perform(get(path).session(session).param("seqHealthInfoId", "81001"))
                .andExpect(model().attributeExists("detail"))
                .andExpect(model().attributeDoesNotExist("errorMessage"));
        for (String seqHealthInfoId : new String[] { "81002", "81003" }) {
            mvc.perform(get(path).session(session).param("seqHealthInfoId", seqHealthInfoId)
                    .param("seqUserId", "43"))
                    .andExpect(model().attributeDoesNotExist("detail"))
                    .andExpect(model().attribute("errorMessage",
                            "健康情報IDの指定が不正なため、健康情報がありません。"));
        }
    }

    /**
     * 計算フォームで必須項目の入力エラーを再表示するときもトークンを発行する。
     *
     * @throws Exception
     *     計算画面の操作に失敗した場合
     */
    @Test
    void rendersTokensOnCalculationForms() throws Exception {
        login();
        var user = new DashboardUserInfo();
        user.setGenderType(0);
        user.setBirthDate(LocalDate.of(2000, 1, 1));
        when(dashboardUserService.findById(42L)).thenReturn(Optional.of(user));
        for (String path : new String[] { "/caloriecalc/index",
                "/breathingcapacity/index" }) {
            var input = mvc.perform(get(path).session(session)).andExpect(status().isOk())
                    .andReturn();
            var error = mvc
                    .perform(
                            post(path).session(session).param("_csrf", token(input, path))
                                    .param("gender", "1"))
                    .andExpect(status().isOk()).andExpect(model().hasErrors())
                    .andReturn();
            var model = error.getModelAndView().getModel();
            if (path.startsWith("/caloriecalc")) {
                assertEquals("0",
                        ((CalorieCalcForm) model.get("calorieCalcForm")).getGender());
            } else {
                assertEquals("0",
                        ((BreathingCapacityForm) model.get("breathingCapacityForm"))
                                .getGender());
            }
            token(error, path);
        }
    }

    /**
     * CSRF拒否時には多重送信トークンを消費せず、有効な確定時にだけ登録とメール送信を行う。
     *
     * @throws Exception
     *     問い合わせ操作に失敗した場合
     */
    @Test
    void verifiesCsrfBeforeConsumingMultiSubmitToken() throws Exception {
        login();
        var input = mvc.perform(get("/inquiry/input").session(session))
                .andExpect(status().isOk()).andReturn();
        var confirm = mvc.perform(post("/inquiry/confirm").session(session)
                .param("_csrf", token(input, "/inquiry/confirm"))
                .param("title", "test").param("type", "1").param("body", "test"))
                .andExpect(view().name("inquiry/confirm")).andReturn();
        String pending = submissionToken(confirm);
        String key = MultiSubmitToken.TOKEN_NAME + ".INQUIRY_CONFIRM";
        assertEquals(pending, session.getAttribute(key));
        mvc.perform(post("/inquiry/complete").session(session).param(MultiSubmitToken.TOKEN_NAME, pending))
                .andExpect(status().isForbidden());
        mvc.perform(post("/inquiry/complete").session(session).param(MultiSubmitToken.TOKEN_NAME, pending)
                .param("_csrf", "invalid")).andExpect(status().isForbidden());
        assertEquals(pending, session.getAttribute(key));
        verify(inquiryManagementService, never()).regist(any());
        verify(inquiryManagementService, never()).sendMail();
        mvc.perform(post("/inquiry/complete").session(session)
                .param(MultiSubmitToken.TOKEN_NAME, pending)
                .param("_csrf", token(confirm, "/inquiry/complete")))
                .andExpect(view().name("inquiry/complete"));
        verify(inquiryManagementService).regist(any());
        verify(inquiryManagementService).sendMail();
        assertNull(session.getAttribute(key));
    }

    /**
     * CSV確認・確定のmultipart送信でトークンを検証し、拒否時の保存や登録を防ぐ。
     *
     * @throws Exception
     *     CSVの送信または登録に失敗した場合
     */
    @Test
    void verifiesMultipartBeforeStorageAndRegistration() throws Exception {
        login();
        var input = mvc.perform(get("/healthinfofile/input").session(session))
                .andExpect(status().isOk()).andReturn();
        byte[] csv = "42,170,65\n".getBytes(StandardCharsets.UTF_8);
        var file = new MockMultipartFile("multipartFile", "test.csv", "text/csv", csv);
        String upload = "/healthinfofile/confirm";
        mvc.perform(multipart(upload).file(file).session(session))
                .andExpect(status().isForbidden());
        mvc.perform(
                multipart(upload).file(file).session(session).param("_csrf", "invalid"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(s3, healthInfoFileRegistService);
        var confirm = mvc
                .perform(multipart(upload).file(file).session(session).param("_csrf",
                        token(input, upload)))
                .andExpect(view().name("healthinfofile/confirm")).andReturn();
        String key = "healthinfo-file-regist/42/"
                + session.getAttribute("healthinfo-file-regist/42");
        var order = inOrder(healthInfoFileRegistService, s3);
        order.verify(healthInfoFileRegistService).formatCheck(anyList(), eq(42L));
        order.verify(s3).putFile(eq(key), same(file));
        String complete = "/healthinfofile/complete";
        mvc.perform(multipart(complete).session(session))
                .andExpect(status().isForbidden());
        mvc.perform(multipart(complete).session(session).param("_csrf", "invalid"))
                .andExpect(status().isForbidden());
        verify(s3, never()).getS3ObjectByKey(anyString());
        verify(healthInfoFileRegistService, never()).regist(anyList(), anyLong());
        when(s3.getS3ObjectByKey(anyString()))
                .thenReturn(new ByteArrayInputStream(csv));
        when(healthSubmissionService.submitAll(any(), eq(42L))).thenReturn(1);
        mvc.perform(multipart(complete).session(session).param("_csrf", token(confirm, complete))
                .param(MultiSubmitToken.TOKEN_NAME, submissionToken(confirm)))
                .andExpect(view().name("healthinfofile/complete"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("健康情報を一括登録しました。")));
        order.verify(s3).getS3ObjectByKey(key);
        order.verify(healthInfoFileRegistService).formatCheck(anyList(), eq(42L));
        order.verify(healthInfoFileRegistService).regist(anyList(), eq(42L));
        order.verify(s3).removeS3ObjectByKeys(key);
    }

    /**
     * 同時刻の11件から新しい10件だけを取得し、目標達成と当日未登録を同時に表示する。
     *
     * @throws Exception
     *     ログインまたはTOP画面の取得に失敗した場合
     */
    @Test
    @Transactional
    @Sql("/fixtures/dashboard-top-history.sql")
    void displaysOnlyLatestTenOnTop() throws Exception {
        login();
        var response = mvc.perform(get("/top").session(session))
                .andExpect(status().isOk())
                .andExpect(model().attribute("needNotice", "Y"))
                .andReturn().getResponse();
        var html = Jsoup.parse(response.getContentAsString(StandardCharsets.UTF_8));
        assertEquals("目標達成", html.select(".ui-goal .ui-caption").text());
        assertEquals(10, html.select("#chart-data tbody tr").size());
        assertEquals(10, html.select("#chart-data [data-weight=60.000]").size());
        assertEquals(5, html.select(".ui-recent [data-status=20]").size());
        assertEquals("20.8", html.select(".ui-stat:nth-child(2) .ui-metric").text());
    }

    /**
     * URLの別人のIDを無視し、年越しの移動平均と目標未設定時の表示を確認する。
     *
     * @throws Exception
     *     認証または画面の取得に失敗した場合
     */
    @Test
    @Transactional
    @Sql("/fixtures/dashboard-analysis.sql")
    void analyzesOnlyPrincipalWithoutGoal() throws Exception {
        login();
        var response = mvc.perform(get("/top").session(session).param("seqUserId", "43")
                .param("period", "custom").param("from", "2024-01-01").param("to", "2024-01-01"))
                .andExpect(status().isOk()).andExpect(view().name("login/top"))
                .andExpect(model().attributeDoesNotExist("goalWeight", "goalDiff"))
                .andExpect(model().attribute("weeklyChange", "+1.0"))
                .andExpect(model().attribute("monthlyChange", "+1.0"))
                .andReturn().getResponse();
        var html = Jsoup.parse(response.getContentAsString(StandardCharsets.UTF_8));
        assertTrue(html.select(".ui-goal").text().contains("未設定"));
        assertTrue(html.select("#analysis-chart[data-goal], progress, option[value=difference]").isEmpty());
        var rows = html.select("#daily-data tbody tr");
        assertEquals(1, rows.size());
        assertEquals("65.000", rows.attr("data-weight"));
        assertEquals("64.500", rows.attr("data-week"));
        assertEquals("64.500", rows.attr("data-month"));
    }

    /**
     * MySQLから目標と測定値を読み取ったTOP画面で、正しいPOSTのみがログアウトできることを確認する。
     *
     * @throws Exception
     *     ログインまたはログアウト操作に失敗した場合
     */
    @Test
    @Transactional
    @Sql("/fixtures/dashboard-top.sql")
    void logsOutOnlyWithVerifiedPost() throws Exception {
        login();
        var page = mvc.perform(get("/top").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("login/top"))
                .andExpect(model().attribute("goalWeight", new BigDecimal("60.000")))
                .andExpect(model().attribute("goalDiff", new BigDecimal("-5.000")))
                .andReturn();
        mvc.perform(get("/logout").session(session)).andExpect(status().isNotFound());
        assertFalse(session.isInvalid());
        rejectPosts("/logout");
        var other = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        mvc.perform(
                post("/logout").session(session).param("_csrf", token(other, "/login")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/healthinfo/input").session(session)).andExpect(status().isOk());
        mvc.perform(
                post("/logout").session(session).param("_csrf", token(page, "/logout")))
                .andExpect(redirectedUrl("/login?isLogout=true"))
                .andExpect(cookie().maxAge("JSESSIONID", 0));
        assertTrue(session.isInvalid());
        mvc.perform(get("/healthinfo/input")).andExpect(redirectedUrl("/login"));
    }

    /**
     * 転送ヘッダーで接続元を上書きさせず、超過や集計障害でも利用者を検索しない。
     *
     * @param output
     *     監査ログ
     * @throws Exception
     *     ログイン処理に失敗した場合
     */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void deniesLimitedRequestsAndFailsClosed(CapturedOutput output) throws Exception {
        String address = "blocked@example.test";
        String source = "192.0.2.53";
        doReturn(Optional.empty()).doThrow(new CannotCreateTransactionException("offline"))
                .when(dashboardAuthenticationAttemptService).reserveLogin(address, source);
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/login").session(session).with(csrf()).with(request -> {
                request.setRemoteAddr(source);
                return request;
            }).header("X-Forwarded-For", "198.51.100.77")
                    .param("mailAddress", address).param("password", "hidden-test-input"))
                    .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error=true"));
            mvc.perform(get("/login").session(session))
                    .andExpect(model().attribute("errorMessage", "ログインできませんでした。入力内容を確認し、時間をおいて再度お試しください。"));
        }
        verify(dashboardAuthenticationAttemptService, times(2)).reserveLogin(address, source);
        verifyNoInteractions(dashboardUserService, dashboardUserRecoverySearchService);
        assertTrue(output.getAll().contains("event=dashboard_login result=failure"));
        assertFalse(output.getAll().contains(address));
        assertFalse(output.getAll().contains(source));
        assertFalse(output.getAll().contains("hidden-test-input"));
    }

    /**
     * 認証失敗の原因によらず共通のメッセージを一度だけ表示し、保護画面に進ませない。
     *
     * @param reason
     *     ログインを拒否する条件
     * @throws Exception
     *     ログイン画面の操作に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "missing", "password", "deleted", "expired", "changed", "unavailable" })
    void showsLoginFailureOnlyOnce(String reason) throws Exception {
        String message = "ログインできませんでした。入力内容を確認し、時間をおいて再度お試しください。";
        var dashboardUserInfo = new DashboardUserInfo();
        dashboardUserInfo.setSeqUserId(42L);
        dashboardUserInfo.setMailAddress(reason + "@example.test");
        dashboardUserInfo.setPassword(passwordEncoder.encode("Example123-テスト用入力"));
        dashboardUserInfo.setDeleteFlag(reason.equals("deleted"));
        dashboardUserInfo.setPasswordExpire(
                LocalDate.of(reason.equals("expired") ? 2000 : 2099, 1, 1));
        if (reason.equals("unavailable")) {
            when(dashboardUserService.findByMailAddress(dashboardUserInfo.getMailAddress()))
                    .thenThrow(new DataAccessResourceFailureException("offline"));
        } else if (!reason.equals("missing")) {
            when(dashboardUserService.findByMailAddress(dashboardUserInfo.getMailAddress()))
                    .thenReturn(Optional.of(dashboardUserInfo));
        }
        // 認証の途中でパスワードが変更された場合は、照合するバージョンが取得できない。
        if (reason.equals("changed")) {
            when(dashboardUserRecoverySearchService.findLoginVersion(42L, dashboardUserInfo.getPassword(), dashboardUserInfo.getMailAddress())).thenReturn(null);
        }
        mvc.perform(post("/login").session(session).with(csrf())
                .param("mailAddress", dashboardUserInfo.getMailAddress())
                .param("password", reason.equals("password") ? "Wrong123" : "Example123-テスト用入力"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error=true"));
        if (reason.equals("changed")) {
            verify(dashboardUserRecoverySearchService).findLoginVersion(42L, dashboardUserInfo.getPassword(), dashboardUserInfo.getMailAddress());
            verify(dashboardUserRecoverySearchService, never()).findCurrentVersion(anyLong());
        } else {
            verifyNoInteractions(dashboardUserRecoverySearchService);
        }
        assertNull(session.getAttribute("seqUserId"));
        mvc.perform(get("/login").session(session))
                .andExpect(model().attribute("errorMessage", message));
        mvc.perform(get("/login").session(session))
                .andExpect(model().attributeDoesNotExist("errorMessage"));
        mvc.perform(get("/healthinforeference/index").session(session))
                .andExpect(redirectedUrl("/login"));
    }

    /**
     * 未認証とダッシュボードの本人情報を持たない認証では登録・照会・出力を許可しない。
     *
     * @throws Exception
     *     保護画面の要求に失敗した場合
     */
    @Test
    void rejectsRequestsWithoutDashboardIdentity() throws Exception {
        for (String path : new String[] { "/healthinfo/input",
                "/healthinforeference/refer",
                "/healthinforeference/csvdownload", "/healthinfo/exceldownload",
                "/healthinfofile/input" }) {
            mvc.perform(get(path)).andExpect(redirectedUrl("/login"));
        }
        mvc.perform(post("/healthinfo/confirm").with(csrf()))
                .andExpect(redirectedUrl("/login"));
        session.setAttribute("seqUserId", 42L);
        mvc.perform(get("/healthinforeference/index").session(session)
                .with(user("guest").roles("GUEST")))
                .andExpect(redirectedUrl("/login"));
        assertTrue(session.isInvalid());
        verifyNoInteractions(healthSubmissionService, healthInfoMailService,
                healthInfoFileRegistService, dashboardUserRecoverySearchService, s3);
    }

    /**
     * バージョン照合のDB障害時は保護処理を停止し、回復後の旧セッションは失効させる。
     *
     * @throws Exception
     *     ログインまたは保護画面の要求に失敗した場合
     */
    @Test
    void preventsAccessDuringVersionLookupFailureAndAfterRecovery() throws Exception {
        login();
        when(dashboardUserRecoverySearchService.findCurrentVersion(42L))
                .thenThrow(new DataAccessResourceFailureException("offline"))
                .thenReturn(4L);
        mvc.perform(get("/healthinforeference/index").session(session))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(get("/healthinfofile/input").session(session))
                .andExpect(redirectedUrl("/login"));
        assertTrue(session.isInvalid());
        verifyNoInteractions(healthSubmissionService, healthInfoMailService,
                healthInfoFileRegistService, s3);
    }

    /**
     * 上下限とその内側の小数を丸めず保存し、CSRF不正時は確定せず多重送信トークンも維持する。
     *
     * @param height
     *     身長の境界値
     * @param weight
     *     体重の境界値
     * @throws Exception
     *     登録画面の要求に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "1, 300", "300, 1", "1.001, 299.999", "299.999, 1.001" })
    void acceptsLimitsAndRejectsUnverifiedCompletion(String height, String weight)
            throws Exception {
        login();
        mvc.perform(post("/healthinfo/confirm").session(session).with(csrf())
                .param("height", height).param("weight", weight))
                .andExpect(view().name("healthinfo/confirm"));
        var saved = (HealthInfoForm) session.getAttribute("healthInfoForm");
        assertEquals(new BigDecimal(height), saved.getHeight());
        assertEquals(new BigDecimal(weight), saved.getWeight());
        String key = MultiSubmitToken.TOKEN_NAME + ".HEALTH_INFO_CONFIRM";
        var pending = session.getAttribute(key);
        assertNotNull(pending);
        mvc.perform(post("/healthinfo/complete").session(session))
                .andExpect(status().isForbidden());
        mvc.perform(post("/healthinfo/complete").session(session)
                .with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
        assertEquals(pending, session.getAttribute(key));
        verifyNoInteractions(healthSubmissionService, healthInfoMailService);
    }

    /**
     * 身長・体重の未入力と範囲外を入力画面に表示し、登録用フォームに保存しない。
     *
     * @param height
     *     入力した身長
     * @param weight
     *     入力した体重
     * @param field
     *     エラー項目
     * @param message
     *     エラーメッセージ
     * @throws Exception
     *     登録画面の要求に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({
            "'', 65, height, 身長が未入力です",
            "170, '', weight, 体重が未入力です",
            "0, 65, height, 身長が不正な値です",
            "301, 65, height, 身長が不正な値です",
            "170, 0, weight, 体重が不正な値です",
            "170, 301, weight, 体重が不正な値です",
            "0.999, 65, height, 身長が不正な値です",
            "300.001, 65, height, 身長が不正な値です",
            "170, 0.999, weight, 体重が不正な値です",
            "170, 300.001, weight, 体重が不正な値です"
    })
    void redisplaysInvalidMeasurements(String height, String weight, String field,
            String message) throws Exception {
        login();
        var result = mvc.perform(post("/healthinfo/confirm").session(session).with(csrf())
                .param("height", height).param("weight", weight))
                .andExpect(view().name("healthinfo/input"))
                .andExpect(model().attributeHasFieldErrors("healthInfoForm", field))
                .andReturn();
        assertTrue(result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .contains(message));
        assertNull(session.getAttribute("healthInfoForm"));
        verifyNoInteractions(healthSubmissionService, healthInfoMailService);
    }

    /**
     * 体組成の範囲・桁数・体重との相関エラーを、違反した入力欄だけに関連付ける。
     *
     * @throws Exception
     *     画面の処理に失敗した場合
     */
    @Test
    void associatesCompositionErrorsWithInputs() throws Exception {
        login();
        var result = mvc.perform(post("/healthinfo/confirm").session(session).with(csrf())
                .param("height", "170").param("weight", "65")
                .param("bodyFatPercentage", "100").param("muscleMass", "65.001")
                .param("waistCircumference", "80.1234"))
                .andExpect(view().name("healthinfo/input"))
                .andExpect(model().attributeHasFieldErrors("healthInfoForm", "compositionValid"))
                .andReturn();
        var page = Jsoup.parse(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(3, page.select("[data-field][aria-invalid=true]").size());
        for (String name : java.util.List.of("bodyFatPercentage", "muscleMass", "waistCircumference")) {
            var field = page.select("#" + name + "[aria-invalid=true]");
            assertEquals(1, field.size());
            assertTrue(field.attr("aria-describedby").contains(name + "-error"));
            assertFalse(page.select("#" + name + "-error:not([hidden])").text().isBlank());
        }
        assertNull(session.getAttribute("healthInfoForm"));
        verifyNoInteractions(healthSubmissionService, healthInfoMailService);
    }

    /**
     * 食品の該当なし、ページ指定と指定重量の再入力を区別する。
     *
     * @throws Exception
     *     画面の処理に失敗した場合
     */
    @Test
    @Transactional
    @Sql("/fixtures/dashboard-food.sql")
    void browsesFoods() throws Exception {
        mvc.perform(get("/foods")).andExpect(status().is3xxRedirection());
        login();
        mvc.perform(get("/foods").session(session).param("name", "該当なし"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("該当する食品はありません")));
        mvc.perform(get("/foods").session(session).param("page", "1"))
                .andExpect(view().name("food/search"));
        mvc.perform(get("/foods").session(session).param("page", "x"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ページを確認")));
        mvc.perform(get("/foods").session(session).param("category_code", "01"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("150 kcal")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("推定 0.1 g 未満")));
        mvc.perform(get("/foods").session(session).param("name", "うどん"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">生<")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">ゆで<")));
        mvc.perform(post("/foods/01039").session(session).with(csrf())
                .param("weight_g", "150"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("95 kcal")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("143 kcal")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("推定 2.0 g")));
        mvc.perform(get("/foods/01999").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("選び直して")));
        mvc.perform(get("/foods/01001").session(session))
                .andExpect(view().name("food/detail"));
        mvc.perform(get("/foods/01001").session(session).param("draft", ""))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("この食品で食事を入力")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("name=\"draft\""))));
        mvc.perform(post("/foods/01001").session(session)).andExpect(status().isForbidden());
        for (String weight : new String[] { "0", "-1", "10000", "1.22", "" }) {
            mvc.perform(post("/foods/01001").session(session).with(csrf())
                    .param("weight_g", weight))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("aria-invalid=\"true\"")))
                    .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("kcal"))));
        }
        mvc.perform(post("/foods/01001").session(session).with(csrf())
                .param("weight_g", "150"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("225 kcal")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("試験用成分表")));
    }

    /**
     * 食品成分表の初回取込前は検索結果が空の状態と区別する。
     *
     * @throws Exception
     *     画面の処理に失敗した場合
     */
    @Test
    void showsMissingMaster() throws Exception {
        login();
        mvc.perform(get("/foods").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("未登録")));
    }

    /**
     * 食事の下書き・単回確定・編集・再利用と削除を実際の認証とMySQLで検証する。
     *
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    @Test
    @Transactional
    @Sql("/fixtures/dashboard-food.sql")
    void recordsMeals() throws Exception {
        mvc.perform(get("/meals")).andExpect(status().is3xxRedirection());
        login();
        insertMealOwners();
        for (String path : new String[] { "/meals/edit/pick", "/meals/edit/favorite", "/meals/edit/unregister",
                "/meals/save", "/meals/delete" }) {
            mvc.perform(post(path).session(session)).andExpect(status().isForbidden());
        }
        var start = mvc.perform(get("/meals/input").session(session)).andExpect(view().name("meal/input")).andReturn();
        var empty = mealEdit(start, "confirm");
        assertTrue(empty.getModelAndView().getModel().containsKey("errors"));
        mvc.perform(get("/foods/01001").session(session).param("draft", draftId(empty)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("食事に追加")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(draftId(empty))));
        var one = mvc.perform(post("/meals/edit/pick").session(session).with(csrf())
                .param("draft", draftId(empty)).param("food_no", "01001").param("selection_hash", selectionHash("01001"))
                .param("weight_g", "150")).andExpect(content().string(org.hamcrest.Matchers.containsString("225 kcal")))
                .andReturn();
        var favorite = mealEdit(one, "favorite");
        var two = mvc.perform(post("/meals/edit/add").session(session).with(csrf())
                .param("draft", draftId(favorite)).param("food_no", "01001"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("375 kcal"))).andReturn();
        var up = mvc.perform(post("/meals/edit/up").session(session).with(csrf())
                .param("draft", draftId(two)).param("index", "1")).andReturn();
        var down = mealEdit(up, "down");
        var invalid = mvc.perform(post("/meals/edit/confirm").session(session).with(csrf())
                .param("draft", draftId(down)).param("weight0", "0").param("date", "2099-01-01"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("今日まで"))).andReturn();
        var fields = Jsoup.parse(invalid.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(1, fields.select("#date[data-field][aria-invalid=true]").size());
        assertEquals(1, fields.select("#weight0[data-field][aria-invalid=true]").size());
        assertEquals(1, fields.select("#weight1[data-field][aria-invalid=false]").size());
        assertTrue(fields.select("#weight0-error").text().contains("小数第1位"));
        assertTrue(fields.select("#weight1-error").hasAttr("hidden"));
        var confirm = mvc.perform(post("/meals/edit/confirm").session(session).with(csrf())
                .param("draft", draftId(invalid)).param("weight0", "150").param("date", "2024-01-01")
                .param("mealType", "LUNCH").param("memo", "確認用").param("total", "999"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("375 kcal"))).andReturn();
        saveMeal(confirm);
        assertNull(session.getAttribute(MultiSubmitToken.TOKEN_NAME + ".MEAL_INPUT"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM MEAL", Integer.class));
        var day = nutritionPage("DAY", "2024-01-01");
        assertTrue(day.select("#energy").text().contains("375 kcal"));
        assertTrue(day.select("#pfc").text().contains("欠損"));
        assertTrue(day.select("#pfc").text().contains("算出不可"));
        assertTrue(day.select("main footer").text().contains("試験版"));
        long id = jdbc.queryForObject("SELECT MEAL_ID FROM MEAL WHERE SEQ_USER_ID = 42", Long.class);
        var edit = mvc.perform(get("/meals/input").session(session).param("edit", Long.toString(id))
                .param("from", "2024-01-01").param("to", "2024-01-02"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("確認用"))).andReturn();
        var removed = mealEdit(edit, "remove");
        saveMeal(mealEdit(removed, "confirm"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM MEAL_DETAIL", Integer.class));
        var week = nutritionPage("WEEK", "2024-01-03");
        assertEquals(7, week.select("#nutrition-days tbody tr").size());
        assertEquals(1, week.select("#nutrition-days tr[data-intake]").size());
        assertTrue(week.select("#energy").text().contains("150 kcal"));
        var reuse = mvc.perform(get("/meals/input").session(session).param("reuse", Long.toString(id)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("変更前"))).andReturn();
        var unregistered = mvc.perform(post("/meals/edit/unregister").session(session).with(csrf())
                .param("draft", draftId(reuse)).param("food_no", "01001")).andReturn();
        saveMeal(mealEdit(unregistered, "confirm"));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM MEAL", Integer.class));
        var history = mvc.perform(get("/meals").session(session).param("date", "2024-01-01"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("確認用"))).andReturn();
        mvc.perform(post("/meals/delete").session(session).with(csrf())
                .param("mealId", Long.toString(id)).param("revision", "2")
                .param("multiSubmitToken", foodSubmissionToken(history))).andExpect(status().is3xxRedirection());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM MEAL WHERE DELETE_FLAG = FALSE", Integer.class));
        var month = nutritionPage("MONTH", "2024-01-01");
        assertEquals(31, month.select("#nutrition-days tbody tr").size());
        assertTrue(month.select("#nutrition-days [data-intake]").isEmpty());
        assertTrue(month.select("#energy").text().contains("食事未登録"));
        jdbc.update("UPDATE MEAL SET SEQ_USER_ID = 43 WHERE DELETE_FLAG = FALSE");
        mvc.perform(get("/nutrition").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("食事未登録")));
        mvc.perform(get("/meals").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("この期間の食事はありません")));
    }

    /**
     * CSRF 違反では確定権を消費せず、本人の目標だけが当日から変わることを確認する。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    @Transactional
    void protectsNutritionGoals() throws Exception {
        mvc.perform(get("/nutrition")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/nutrition/goals")).andExpect(status().is3xxRedirection());
        login();
        insertMealOwners();
        var goals = mvc.perform(get("/nutrition/goals").session(session))
                .andExpect(view().name("nutrition/goals")).andReturn();
        String token = foodSubmissionToken(goals);
        mvc.perform(post("/nutrition/goals").session(session).param("multiSubmitToken", token))
                .andExpect(status().isForbidden());
        mvc.perform(post("/nutrition/goals").session(session).param("multiSubmitToken", token)
                .param("_csrf", "invalid")).andExpect(status().isForbidden());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM NUTRITION_GOAL", Integer.class));
        var accepted = mvc.perform(post("/nutrition/goals").session(session)
                .param("_csrf", token(goals, "/nutrition/goals"))
                .param("multiSubmitToken", token).param("seqUserId", "43")
                .param("energyKcal", "2000").param("proteinG", "0.1").param("fatG", "")
                .param("carbohydrateG", "9999.9"))
                .andExpect(redirectedUrl("/nutrition")).andExpect(flash().attributeExists("notice")).andReturn();
        assertNull(session.getAttribute(MultiSubmitToken.TOKEN_NAME + ".NUTRITION_GOALS"));
        // 通知を発生させず、実際に処理した要求とハンドラーで再送の拒否を確認する。
        assertThrows(SystemException.class, () -> new DashboardAuthInterceptor().preHandle(
                accepted.getRequest(), accepted.getResponse(), accepted.getHandler()));
        assertEquals(42L, jdbc.queryForObject("SELECT SEQ_USER_ID FROM NUTRITION_GOAL", Long.class));
        var daily = mvc.perform(get("/nutrition").session(session))
                .andExpect(view().name("nutrition/index")).andReturn();
        var page = Jsoup.parse(daily.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertTrue(page.select("#energy").text().contains("2000 kcal"));
        assertTrue(page.select("#energy").text().contains("食事未登録"));
        assertTrue(page.select("#energy").text().contains("算出不可"));
        assertEquals(2000, jdbc.queryForObject("SELECT ENERGY_KCAL FROM NUTRITION_GOAL", Integer.class));
    }

    /**
     * 入力エラーの項目と元の値を復元し、新しいトークンでのみ再操作できる。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    @Transactional
    void correctsNutritionGoalsBeforeUpdating() throws Exception {
        login();
        insertMealOwners();
        var goals = mvc.perform(get("/nutrition/goals").session(session)).andReturn();
        String token = foodSubmissionToken(goals);
        mvc.perform(post("/nutrition/goals").session(session).with(csrf())
                .param("multiSubmitToken", token).param("energyKcal", "100000").param("proteinG", "0.01")
                .param("fatG", "-1").param("carbohydrateG", "1e2"))
                .andExpect(redirectedUrl("/nutrition/goals"));
        var retry = mvc.perform(get("/nutrition/goals").session(session))
                .andExpect(model().attributeHasFieldErrors("goalForm", "energyKcal", "proteinG", "fatG", "carbohydrateG"))
                .andReturn();
        var page = Jsoup.parse(retry.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(4, page.select("input[aria-invalid=true]").size());
        assertEquals("1e2", page.select("#carbohydrateG").val());
        assertNotEquals(token, foodSubmissionToken(retry));
        mvc.perform(post("/nutrition/goals").session(session).with(csrf())
                .param("multiSubmitToken", foodSubmissionToken(retry)).param("energyKcal", "").param("proteinG", "")
                .param("fatG", "").param("carbohydrateG", ""))
                .andExpect(redirectedUrl("/nutrition/goals")).andExpect(flash().attribute("confirmClear", true));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM NUTRITION_GOAL", Integer.class));
        var confirm = mvc.perform(get("/nutrition/goals").session(session))
                .andExpect(model().attribute("confirmClear", true)).andReturn();
        mvc.perform(post("/nutrition/goals").session(session).with(csrf())
                .param("multiSubmitToken", foodSubmissionToken(confirm)).param("energyKcal", "").param("proteinG", "")
                .param("fatG", "").param("carbohydrateG", "").param("clear", "confirmed"))
                .andExpect(redirectedUrl("/nutrition"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM NUTRITION_GOAL WHERE ENERGY_KCAL IS NULL", Integer.class));
    }

    /**
     * 食品検索から直接記録する場合も、元の起点日を初期値とし保存後に同じ月へ戻る。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    @Transactional
    @Sql("/fixtures/dashboard-food.sql")
    void returnsToSelectedMonthAfterFoodSelection() throws Exception {
        login();
        insertMealOwners();
        String origin = "MONTH:2024-02-29";
        mvc.perform(get("/foods").session(session).param("nutrition", origin))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("栄養管理へ戻る")));
        var pick = mvc.perform(post("/meals/edit/pick").session(session).with(csrf())
                .param("nutrition", origin).param("food_no", "01039").param("selection_hash", selectionHash("01039"))
                .param("weight_g", "200")).andReturn();
        var confirm = mealEdit(pick, "confirm");
        mvc.perform(post("/meals/save").session(session).with(csrf())
                .param("draft", draftId(confirm)).param("multiSubmitToken", foodSubmissionToken(confirm)))
                .andExpect(redirectedUrl("/nutrition?period=MONTH&date=2024-02-29"));
        var month = nutritionPage("MONTH", "2024-02-29");
        assertEquals(29, month.select("#nutrition-days tbody tr").size());
        assertEquals("190", month.select("#nutrition-days tr[data-label=2024-02-29]").attr("data-intake"));
        assertTrue(month.select("#energy").text().contains("目標未設定"));
        assertEquals(java.util.List.of("10.0 %", "0.0 %", "90.0 %"), month.select("#pfc dd").eachText());
        assertEquals(1, nutritionPage("DAY", "2024-02-30").select("#date[aria-invalid=true]").size());
        assertEquals(1, nutritionPage("YEAR", "2024-02-29").select("#period[aria-invalid=true]").size());
    }

    /**
     * 最初の週も月曜から表示し、食事を記録できる日だけを履歴に渡す。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    @Transactional
    void limitsMealLinksInFirstWeek() throws Exception {
        login();
        insertMealOwners();
        var week = nutritionPage("WEEK", "1001-01-01");
        assertEquals(7, week.select("#nutrition-days tbody tr").size());
        var dates = week.select("#nutrition-days a[href]");
        assertEquals(java.util.List.of("1001-01-01", "1001-01-02", "1001-01-03", "1001-01-04"), dates.eachText());
        assertTrue(week.select("main a[href^='/meals?from=']").attr("href")
                .startsWith("/meals?from=1001-01-01&to=1001-01-04&"));
    }

    /**
     * 同意と実行をPOSTだけに限定し、改変した所有者、確認漏れ、二重送信を検査する。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    @Transactional
    void protectsAiHealthPosts() throws Exception {
        login();
        insertMealOwners();
        rejectPosts("/ai-health/run");
        rejectPosts("/ai-health/settings");
        assertFalse(aiHealthConsentService.find(42).active());
        var settings = aiPage("/ai-health/settings");
        assertTrue(settings.select("input[name=agreed][checked]").isEmpty());
        mvc.perform(post("/ai-health/settings").session(session).with(csrf()).param("operation", "agree")
                .param("generation", "0").param("version", "v1")
                .param("multiSubmitToken", settings.select("input[name=multiSubmitToken]").val()))
                .andExpect(redirectedUrl("/ai-health/settings")).andExpect(flash().attributeExists("problem"));
        assertFalse(aiHealthConsentService.find(42).active());
        mvc.perform(post("/ai-health/settings").session(session).with(csrf()).param("operation", "agree")
                .param("generation", "0").param("version", "v1").param("agreed", "true").param("seq_user_id", "43")
                .param("multiSubmitToken", aiPage("/ai-health/settings").select("input[name=multiSubmitToken]").val()))
                .andExpect(redirectedUrl("/ai-health/settings"));
        assertTrue(aiHealthConsentService.find(42).active());
        assertFalse(aiHealthConsentService.find(42).scheduled());
        assertFalse(aiHealthConsentService.find(43).active());
        var page = aiPage("/ai-health?days=30");
        String end = page.select("input[name=end]").val();
        mvc.perform(post("/ai-health/run").session(session).with(csrf()).param("days", "30").param("end", end)
                .param("generation", "1").param("multiSubmitToken", page.select("input[name=multiSubmitToken]").val()))
                .andExpect(redirectedUrl("/ai-health")).andExpect(flash().attributeExists("problem"));
        verifyNoInteractions(aiHealthAnalysisService);
        String token = aiPage("/ai-health?days=30").select("input[name=multiSubmitToken]").val();
        when(aiHealthAnalysisService.manual(42, 30, LocalDate.parse(end), 1))
                .thenReturn(new AiHealthAnalysisService.Outcome(87L, "PROCESSING", null, false, null));
        var run = post("/ai-health/run").session(session).with(csrf()).param("days", "30").param("end", end)
                .param("generation", "1").param("confirmed", "true").param("seq_user_id", "43")
                .param("multiSubmitToken", token);
        mvc.perform(run).andExpect(redirectedUrl("/ai-health/history/87"));
        mvc.perform(run).andExpect(redirectedUrl("/ai-health/history")).andExpect(flash().attributeExists("problem"))
                .andExpect(result -> assertInstanceOf(SystemException.class, result.getResolvedException()));
        verify(aiHealthAnalysisService).manual(42, 30, LocalDate.parse(end), 1);
        verifyNoMoreInteractions(aiHealthAnalysisService);
    }

    /**
     * 架空の保存結果を使い、エスケープ、本人限定、検索とページ境界、撤回後の履歴を確認する。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    @Transactional
    void displaysOnlyOwnedAiReportsWithoutGenerating() throws Exception {
        login();
        insertMealOwners();
        aiHealthConsentService.agree(42, "v1", 0);
        var end = LocalDate.now();
        jdbc.update("""
                INSERT INTO HEALTH_INFO (SEQ_USER_ID, HEIGHT, WEIGHT, BMI, STANDARD_WEIGHT, HEALTH_INFO_REG_DATE,
                    SEQ_BMI_RANGE_MT_ID, REG_DATE, UPDATE_DATE) VALUES (42, 170, 62, 21, 64, ?, 1, NOW(), NOW())
                """, end.atStartOfDay());
        var digest = aiHealthAggregationService.aggregate(42, AiHealthAnalysisPeriod.ending("WEEKLY", end))
                .orElseThrow().inputDigest();
        for (int id = 1; id <= 22; id++) {
            jdbc.update("""
                    INSERT INTO AI_HEALTH_ANALYSIS (ANALYSIS_ID, SEQ_USER_ID, PERIOD_TYPE, EXECUTION_TYPE,
                        START_DATE, END_DATE, INPUT_DIGEST, MODEL_ID, ROUTE_ID, PROMPT_VERSION, STUB, CONSENT_GENERATION,
                        SCHEDULE_GENERATION, STATUS, RESULT_JSON, STARTED_AT, COMPLETED_AT, EXPIRES_AT)
                    VALUES (?, ?, 'WEEKLY', 'SCHEDULED', ?, ?, ?, 'fixture', 'local', ?, TRUE, 1, 1, 'SUCCESS',
                        '{"summary":"<script>fixture</script>","bodyAnalysis":"<img src=x>","goalAnalysis":null,
                        "exerciseAnalysis":null,"nutritionAnalysis":null,"recommendations":["<b>提案</b>"],
                        "precautions":[],"insufficientData":["食事"]}', NOW(), NOW(), DATE_ADD(NOW(), INTERVAL 1 DAY))
                    """, id, id == 22 ? 43 : 42, end.minusDays(6), end, digest, "fixture-" + id);
        }
        for (String path : new String[] { "/top", "/ai-health", "/ai-health/history", "/ai-health/history/21" }) {
            var main = aiPage(path).select("main");
            assertTrue(main.text().contains("<script>fixture</script>"), path);
            assertTrue(main.select("script, img[src=x]").isEmpty(), path);
            assertTrue(main.text().contains("サンプル"), path);
        }
        String filter = "/ai-health/history?type=WEEKLY&from=" + end + "&to=" + end;
        var first = aiPage(filter);
        assertEquals(20, first.select("#ai-history article").size());
        String next = first.select("a[aria-label=次のページ]").attr("href");
        assertEquals(filter + "&page=1", next);
        assertEquals(1, aiPage(next).select("#ai-history article").size());
        assertTrue(aiPage("/ai-health/history?type=MONTHLY").select("#ai-history article").isEmpty());
        assertTrue(aiPage("/ai-health/history?to=" + end.minusDays(1)).select("#ai-history article").isEmpty());
        assertTrue(aiPage("/ai-health/history?from=invalid").select("main [role=alert]").hasText());
        var other = aiPage("/ai-health/history/22?seq_user_id=43").select("main");
        assertEquals(aiPage("/ai-health/history/99").select("main").text(), other.text());
        assertFalse(other.text().contains("fixture"));
        aiHealthConsentService.stop(42, 1);
        assertFalse(aiPage("/top").select("#ai-overview").text().contains("fixture"));
        assertTrue(aiPage("/ai-health/history/21").select("#ai-result").text().contains("fixture"));
        verifyNoInteractions(aiHealthAnalysisService);
    }

    /**
     * 分析結果の取得障害はホームの既存機能や表示に影響させない。
     *
     * @throws Exception
     *     画面操作に失敗した場合
     */
    @Test
    @Transactional
    void keepsTopAvailableOnAiFailure() throws Exception {
        login();
        insertMealOwners();
        aiHealthConsentService.agree(42, "v1", 0);
        doThrow(new DataAccessResourceFailureException("fixture-error")).when(aiHealthAnalysisHistoryService).latestReport(42, null);
        var top = aiPage("/top");
        assertTrue(top.select("#ai-overview").text().contains("取得できません"));
        assertFalse(top.text().contains("fixture-error"));
        assertEquals("今日の健康記録", top.select("h1").text());
        verifyNoInteractions(aiHealthAnalysisService);
    }

    /**
     * 本人の画面に表示された値とグラフの元データを検証する。
     *
     * @param period
     *     集計単位
     * @param date
     *     起点日
     * @return 描画後の画面
     * @throws Exception
     *     画面操作に失敗した場合
     */
    private org.jsoup.nodes.Document nutritionPage(String period, String date) throws Exception {
        var result = mvc.perform(get("/nutrition").session(session).param("period", period).param("date", date))
                .andExpect(view().name("nutrition/index")).andReturn();
        return Jsoup.parse(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /**
     * 認証済みのGETを通常のテンプレートまで描画する。
     *
     * @param path
     *     本人の画面パス
     * @return 描画後のHTML
     * @throws Exception
     *     画面操作に失敗した場合
     */
    private org.jsoup.nodes.Document aiPage(String path) throws Exception {
        var response = mvc.perform(get(path).session(session)).andExpect(status().isOk()).andReturn().getResponse();
        return Jsoup.parse(response.getContentAsString(StandardCharsets.UTF_8));
    }

    /** 食事、目標、分析の所有者を区別するため、認証本人と別の一般利用者を用意する。 */
    private void insertMealOwners() {
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE, RECOVERY_VERSION)
                VALUES (42, 'fixture', 'fixture-42', '2099-01-01', NOW(), NOW(), 3),
                       (43, 'fixture', 'fixture-43', '2099-01-01', NOW(), NOW(), 3)
                """);
    }

    /**
     * 下書きの識別子を渡して明細を操作する。
     *
     * @param page
     *     直前の画面
     * @param action
     *     操作名
     * @throws Exception
     *     検証中に例外が発生した場合
     * @return 操作後の画面
     */
    private MvcResult mealEdit(MvcResult page, String action) throws Exception {
        return mvc.perform(post("/meals/edit/" + action).session(session).with(csrf())
                .param("draft", draftId(page))).andExpect(view().name("meal/input")).andReturn();
    }

    /**
     * 確認画面のトークンで保存を確定する。
     *
     * @param page
     *     確認画面
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    private void saveMeal(MvcResult page) throws Exception {
        mvc.perform(post("/meals/save").session(session).with(csrf())
                .param("draft", draftId(page)).param("multiSubmitToken", foodSubmissionToken(page)))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("notice"));
    }

    /**
     * 食事入力の下書き識別子を取得する。
     *
     * @param page
     *     表示中の入力
     * @return 照合用ID
     */
    private String draftId(MvcResult page) {
        return (String) page.getModelAndView().getModel().get("draft");
    }

    /**
     * 確定用の多重送信防止トークンを取得する。
     *
     * @param page
     *     食事入力、履歴または目標設定
     * @return トークン
     */
    private String foodSubmissionToken(MvcResult page) {
        var html = Jsoup.parse(new String(page.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8));
        var value = html.select("input[name=multiSubmitToken]").val();
        assertFalse(value.isBlank());
        return value;
    }

    /**
     * ログインフォームのトークンと架空のユーザで実際の認証フィルターを通過する。
     *
     * @throws Exception
     *     認証または画面の描画に失敗した場合
     */
    private void login() throws Exception {
        login("");
    }

    /**
     * 認証後に想定するオリジンへ遷移することを確認する。
     *
     * @param origin
     *     ALB 経由の公開オリジン。local は相対パスを使うため空文字列
     * @throws Exception
     *     認証または画面の描画に失敗した場合
     */
    private void login(String origin) throws Exception {
        var user = new DashboardUserInfo();
        user.setSeqUserId(42L);
        user.setMailAddress("member@example.test");
        user.setPassword(passwordEncoder.encode("Example123-テスト用入力"));
        user.setDeleteFlag(false);
        user.setPasswordExpire(LocalDate.of(2099, 1, 1));
        when(dashboardUserService.findByMailAddress(user.getMailAddress()))
                .thenReturn(Optional.of(user));
        when(dashboardUserRecoverySearchService.findLoginVersion(42L, user.getPassword(), user.getMailAddress())).thenReturn(3L);
        when(dashboardUserRecoverySearchService.findCurrentVersion(42L)).thenReturn(3L);
        var input = mvc.perform(get("/login").session(session)).andExpect(status().isOk())
                .andReturn();
        String anonymousId = session.getId();
        mvc.perform(post("/login").session(session).with(request -> {
            request.setRequestedSessionId(anonymousId);
            request.setRequestedSessionIdValid(true);
            return request;
        }).param("_csrf", token(input, "/login"))
                .param("mailAddress", user.getMailAddress())
                .param("password", "Example123-テスト用入力"))
                .andExpect(redirectedUrl(origin + "/top"))
                .andExpect(authenticated().withUsername("42"));
        assertNotEquals(anonymousId, session.getId());
        assertEquals(42L, session.getAttribute("seqUserId"));
    }

    /**
     * トークンがない場合と不正な場合に同じセッションで拒否されることを確認する。
     *
     * @param path
     *     POST送信先
     * @throws Exception
     *     リクエストの実行に失敗した場合
     */
    private void rejectPosts(String path) throws Exception {
        mvc.perform(post(path).session(session)).andExpect(status().isForbidden());
        mvc.perform(post(path).session(session).param("_csrf", "invalid"))
                .andExpect(status().isForbidden());
    }

    /**
     * 確認画面の確定フォームにだけ多重送信トークンが一つあることを確認する。
     *
     * @param result
     *     確認画面の描画結果
     * @return 送信する多重送信トークン
     */
    private String submissionToken(MvcResult result) {
        var page = Jsoup.parse(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8));
        var fields = page.select("form[action$=/complete] input[type=hidden][name=multiSubmitToken]");
        assertEquals(1, fields.size());
        assertFalse(fields.val().isBlank());
        return fields.val();
    }

    /**
     * 共通ヘッダーと本文のフォームを区別して送信先ごとのトークンを取得する。
     *
     * @param result
     *     Thymeleafの描画結果
     * @param action
     *     対象フォームの送信先
     * @return 画面から送信するCSRFトークン
     */
    private String token(MvcResult result, String action) {
        String html = new String(result.getResponse().getContentAsByteArray(),
                StandardCharsets.UTF_8);
        var form = Pattern.compile("<form\\b[^>]*action=\"" + Pattern.quote(action)
                + "\"[^>]*>.*?</form>", Pattern.DOTALL).matcher(html);
        assertTrue(form.find(), action);
        assertTrue(form.group().contains("method=\"post\""), action);
        var input = CSRF_INPUT.matcher(form.group());
        assertTrue(input.find(), action);
        String value = input.group(1);
        assertFalse(input.find(), action);
        return value;
    }

    /**
     * 画面が発行したCSRF・多重送信トークンと偽の対象IDで操作する。
     *
     * @param operation
     *     発行または失効
     * @param password
     *     本人確認の入力値
     * @return 操作結果
     * @throws Exception
     *     画面要求に失敗した場合
     */
    private MvcResult changeKey(String operation, String password) throws Exception {
        String path = "/accountsetting/api-key";
        var page = mvc.perform(get(path).session(session)).andExpect(status().isOk())
                .andExpect(model().attributeDoesNotExist("issuedKey")).andReturn();
        var token = Jsoup.parse(page.getResponse().getContentAsString()).select("input[name=multiSubmitToken]").val();
        return mvc.perform(post(path).session(session).param("_csrf", token(page, path))
                .param(MultiSubmitToken.TOKEN_NAME, token).param("seqUserId", "43")
                .param("currentPassword", password).param("operation", operation))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(view().name("dashboard-user/setting/api-key")).andReturn();
    }

    /**
     * 食品の詳細画面が返した確認値をそのまま送る。
     *
     * @param foodNo
     *     食品番号
     * @return 食品選択時の確認値
     * @throws Exception
     *     食品詳細を表示できない場合
     */
    private String selectionHash(String foodNo) throws Exception {
        var response = mvc.perform(get("/foods/" + foodNo).session(session)).andReturn().getResponse();
        return org.jsoup.Jsoup.parse(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
                .selectFirst("input[name=selection_hash]").val();
    }
}
