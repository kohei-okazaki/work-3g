package jp.co.ha.dashboard.healthinfo;

import static org.hamcrest.Matchers.*;
import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import jakarta.servlet.MultipartConfigElement;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.healthinfo.service.HealthApiKeyService;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.dashboard.DashboardMySqlTest;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 認証済み画面から専用MySQLの健康情報を照会し、本人限定のファイル入出力を検証する。
 *
 * @version 1.0.0
 */
@DashboardMySqlTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Transactional
public class HealthInfoWebTest {

    /** 照会CSVを開発用の保存領域から分離する一時ディレクトリ */
    @TempDir
    static Path outputDirectory;
    /** 本人の一括登録ファイル名を保存するセッションキー */
    private static final String FILE_KEY = "healthinfo-file-regist/42";
    /** セッション失効判定の照合先 */
    @MockitoBean
    private DashboardUserRecoverySearchService dashboardUserRecoverySearchService;
    /** ログイン用の利用者情報取得先 */
    @MockitoBean
    private DashboardUserService dashboardUserService;
    /** 登録APIに渡す一時キーの発行元 */
    @MockitoBean
    private HealthApiKeyService healthApiKeyService;
    /** 健康情報の外部登録先 */
    @MockitoBean
    private HealthInfoRegistApi api;
    /** 通信ログの送信先 */
    @MockitoBean
    private ApiLogComponent apiLogComponent;
    /** ファイルの外部保存先 */
    @MockitoBean
    private AwsS3Component s3;
    /** 登録完了通知の送信先 */
    @MockitoBean
    private AwsSesComponent ses;
    /** 認証した利用者の画面操作 */
    private MockMvc mvc;
    /** 画面間で共有する検索条件と登録情報 */
    private MockHttpSession session;
    /** 確認画面から取得した一括登録の多重送信トークン */
    private String uploadToken;

    /**
     * 少数のデータで複数ページと全件出力の違いを検証する。
     *
     * @param registry
     *     テスト専用設定の登録先
     */
    @DynamicPropertySource
    static void configureDownloads(DynamicPropertyRegistry registry) {
        registry.add("server.address", () -> "127.0.0.1");
        registry.add("reference.file.path", () -> outputDirectory.toString());
        registry.add("system.paging", () -> "2");
    }

    /**
     * 通常のセキュリティチェーンで本人と回復バージョンが一致する状態を用意する。
     *
     * @param context
     *     画面テスト用コンテキスト
     */
    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        when(dashboardUserRecoverySearchService.findCurrentVersion(42L)).thenReturn(3L);
        session = new MockHttpSession(context.getServletContext());
        session.setAttribute("seqUserId", 42L);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .defaultRequest(get("/").session(session)
                        .with(user(new DashboardAuthInfo(42L, 3L, Instant.now()))))
                .build();
    }

    /**
     * 日付境界と所有者を照合し、グラフと代替表の記録が表示ページ内で古い順に並ぶことを検証する。
     *
     * @throws Exception
     *     照会に失敗した場合
     */
    @Test
    @Sql("/fixtures/dashboard-reference.sql")
    void displaysOnlyActiveMeasurementsOnTheSelectedDay() throws Exception {
        mvc.perform(get("/healthinforeference/index"))
                .andExpect(view().name("healthinforeference/index"))
                .andExpect(model().attribute("isRefered", false));
        for (String flag : List.of("0", "1")) {
            var rendered = mvc
                    .perform(get("/healthinforeference/refer").param("seqUserId", "43")
                            .param("healthInfoRegDateSelectFlag", flag)
                            .param("fromHealthInfoRegDate", "2024-02-29")
                            .param("toHealthInfoRegDate",
                                    flag.equals("0") ? "2024-02-29" : "2024-03-01"))
                    .andExpect(view().name("healthinforeference/index"))
                    .andExpect(model().attribute("isRefered", true))
                    .andExpect(model().attribute("hasResult", true))
                    .andExpect(model().attribute("label",
                            List.of("2024/02/29 00:00:00", "2024/02/29 23:59:59")))
                    .andExpect(model().attribute("weight",
                            List.of(new BigDecimal("61.000"), new BigDecimal("62.000"))))
                    .andReturn();
            var document = Jsoup.parse(rendered.getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertEquals(flag.equals("1"), document.select("#toDateWrapper[hidden]").size() == 1);
            assertEquals(flag.equals("1"), document.select("#toHealthInfoRegDate").hasAttr("disabled"));
            assertEquals("chart-data", document.select("canvas#chart[role=img]").attr("aria-details"));
            var points = document.select("#chart-data tbody tr[data-label]");
            assertEquals(List.of("2024/02/29 00:00:00", "2024/02/29 23:59:59"), points.eachAttr("data-label"));
            assertEquals(List.of("61.000", "62.000"), points.eachAttr("data-weight"));
            assertEquals(points.eachAttr("data-label"), points.select("th[scope=row]").eachText());
            assertEquals(points.eachAttr("data-weight"), points.select("td:nth-child(2)").eachText());
            var result = rendered.getModelAndView().getModel();
            var rows = (List<?>) result.get("resultList");
            assertEquals(List.of(82003L, 82002L),
                    rows.stream().map(HealthInfoReferenceDto.class::cast)
                            .map(HealthInfoReferenceDto::getSeqHealthInfoId).toList());
            assertEquals(2L, ((PagingView) result.get("paging")).getTotalRecordNum());
            assertSame(result.get("form"),
                    session.getAttribute("healthInfoReferenceDto"));
        }
    }

    /**
     * 単日検索で未指定の条件をURLに含めず、画面のリンクで次ページと前ページを往復できる。
     *
     * @throws Exception
     *     照会に失敗した場合
     */
    @Test
    @Sql("/fixtures/dashboard-reference.sql")
    @Sql(statements = "UPDATE HEALTH_INFO SET HEALTH_INFO_REG_DATE = '2024-02-29 12:00:00' "
            + "WHERE SEQ_HEALTH_INFO_ID = 82001")
    void pagesThroughOneDayWithoutAnEndDate() throws Exception {
        var first = mvc.perform(get("/healthinforeference/refer")
                .param("healthInfoRegDateSelectFlag", "1")
                .param("fromHealthInfoRegDate", "2024-02-29"))
                .andExpect(model().hasNoErrors()).andReturn();
        var document = Jsoup.parse(first.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String next = document.select("a[aria-label=次のページ]").attr("href");
        assertFalse(next.contains("toHealthInfoRegDate"));
        assertFalse(next.contains("null"));
        var second = mvc.perform(get(URI.create(next)))
                .andExpect(model().hasNoErrors())
                .andExpect(model().attribute("label", List.of("2024/02/29 00:00:00")))
                .andReturn();
        var secondPage = Jsoup.parse(second.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertWorkbook("/healthinforeference/exceldownload", 3, "****");
        String previous = secondPage.select("a[aria-label=前のページ]").attr("href");
        mvc.perform(get(URI.create(previous)))
                .andExpect(model().hasNoErrors())
                .andExpect(model().attribute("label",
                        List.of("2024/02/29 12:00:00", "2024/02/29 23:59:59")));
    }

    /**
     * 旧ページリンクに残った終了日は単日検索の日付変換の対象にしない。
     *
     * @throws Exception
     *     照会に失敗した場合
     */
    @Test
    @Sql("/fixtures/dashboard-reference.sql")
    void ignoresAnObsoleteEndDateOnSingleDayLinks() throws Exception {
        mvc.perform(get("/healthinforeference/refer")
                .param("healthInfoRegDateSelectFlag", "1")
                .param("fromHealthInfoRegDate", "2024-02-29")
                .param("toHealthInfoRegDate", "null"))
                .andExpect(model().hasNoErrors())
                .andExpect(model().attribute("resultList", hasSize(2)));
    }

    /**
     * 健康情報IDの指定時は日付より本人の健康情報IDによる検索を優先し、他人・削除済み・未登録を区別しない。
     *
     * @throws Exception
     *     照会に失敗した場合
     */
    @Test
    @Sql("/fixtures/dashboard-reference.sql")
    void givesPriorityToTheIdWithoutExposingOtherOwners() throws Exception {
        for (String seqHealthInfoId : List.of("82002", "82005", "82006", "99999999")) {
            boolean own = "82002".equals(seqHealthInfoId);
            var result = mvc
                    .perform(
                            get("/healthinforeference/refer").param("seqHealthInfoId", seqHealthInfoId)
                                    .param("seqUserId", "43")
                                    .param("fromHealthInfoRegDate", "2020-01-01"))
                    .andExpect(model().hasNoErrors())
                    .andExpect(model().attribute("hasResult", own))
                    .andExpect(model().attribute("resultList", hasSize(own ? 1 : 0)))
                    .andReturn();
            var model = result.getModelAndView().getModel();
            assertEquals(own ? 1 : 0,
                    ((PagingView) model.get("paging")).getTotalRecordNum());
            assertEquals(Long.valueOf(seqHealthInfoId),
                    ((HealthInfoReferenceDto) session
                            .getAttribute("healthInfoReferenceDto"))
                                    .getSeqHealthInfoId());
            if (!own) {
                assertTrue(result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                        .contains("健康情報の登録がありません"));
            }
        }
    }

    /**
     * 条件不正時はエラー項目を示し、出力に使う前回の検索条件を上書きしない。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param flag
     *     直接指定フラグ
     * @param from
     *     開始日
     * @param to
     *     終了日
     * @param field
     *     入力エラー項目
     * @throws Exception
     *     検索画面の描画に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({
            "'', 0, '', '', fromHealthInfoRegDate",
            "'', 1, '', '', fromHealthInfoRegDate",
            "'', 0, 2024-02-29, '', toHealthInfoRegDate",
            "'', 0, 2024-02-29, null, toHealthInfoRegDate",
            "'', 0, 2024-03-01, 2024-02-29, toHealthInfoRegDate",
            "'', 1, 2023-02-29, '', fromHealthInfoRegDate",
            "'', 0, 2024/02/29, 2024-03-01, fromHealthInfoRegDate",
            "'', 0, 2024-02-29, 2024-02-30, toHealthInfoRegDate",
            "42, 0, '', 2024-02-29, fromHealthInfoRegDate",
            "42, 1, 2024-02-29T00:00:00, '', fromHealthInfoRegDate",
            "123456789, 1, 2024-02-29, '', seqHealthInfoId",
            "abc, 1, 2024-02-29, '', seqHealthInfoId",
            "'', 2, 2024-02-29, 2024-03-01, healthInfoRegDateSelectFlag"
    })
    void preservesLastSearchOnInvalidInput(String seqHealthInfoId, String flag, String from, String to,
            String field)
            throws Exception {
        var previous = new HealthInfoReferenceDto();
        session.setAttribute("healthInfoReferenceDto", previous);
        mvc.perform(get("/healthinforeference/refer").param("seqHealthInfoId", seqHealthInfoId)
                .param("healthInfoRegDateSelectFlag", flag)
                .param("fromHealthInfoRegDate", from).param("toHealthInfoRegDate", to))
                .andExpect(view().name("healthinforeference/index"))
                .andExpect(
                        model().attributeHasFieldErrors("healthInfoReferenceForm", field))
                .andExpect(model().attributeDoesNotExist("resultList", "paging"));
        assertSame(previous, session.getAttribute("healthInfoReferenceDto"));
    }

    /**
     * 2ページ目から出力しても全ページの本人分だけが対象になり、CSVのマスクと保存先も本人設定に従う。
     *
     * @throws Exception
     *     検索またはファイル出力に失敗した場合
     */
    @Test
    @Sql("/fixtures/dashboard-reference.sql")
    void downloadsEveryMatchingPageUsingTheSavedSearch() throws Exception {
        var page = mvc.perform(get("/healthinforeference/refer").param("page", "1")
                .param("fromHealthInfoRegDate", "2024-02-28")
                .param("toHealthInfoRegDate", "2024-02-29"))
                .andExpect(model().attribute("label", List.of("2024/02/28 23:59:59")))
                .andReturn().getModelAndView().getModel();
        var paging = (PagingView) page.get("paging");
        assertEquals(3, paging.getTotalRecordNum());
        assertEquals(2, paging.getTotalPage());
        assertTrue(paging.getPreviousHref().contains("toHealthInfoRegDate=2024-02-29"));
        assertFalse(paging.getPreviousHref().contains("null"));
        var response = mvc
                .perform(get("/healthinforeference/csvdownload").param("seqUserId", "43"))
                .andExpect(status().isOk())
                .andExpect(
                        content().contentTypeCompatibleWith("application/octet-stream"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Content-Disposition",
                        matchesPattern("attachment; filename=[0-9]{14}\\.csv")))
                .andReturn().getResponse();
        var rows = response.getContentAsString().lines().toList();
        assertEquals(List.of("42,****,****,****,****,2024/02/29 23:59:59",
                "42,****,****,****,****,2024/02/29 00:00:00",
                "42,****,****,****,****,2024/02/28 23:59:59"), rows);
        var saved = ArgumentCaptor.forClass(File.class);
        String fileName = response.getHeader("Content-Disposition")
                .substring("attachment; filename=".length());
        verify(s3).putFile(eq("healthinfo-file-reference/42/" + fileName),
                saved.capture());
        assertEquals(outputDirectory.resolve("42").resolve(fileName),
                saved.getValue().toPath());
        assertEquals(rows, Files.readAllLines(saved.getValue().toPath()));
        assertEquals(String.join(System.lineSeparator(), rows),
                response.getContentAsString());
        assertEquals(response.getContentAsString() + System.lineSeparator(),
                Files.readString(saved.getValue().toPath()));
        assertWorkbook("/healthinforeference/exceldownload", 3, "****");
    }

    /**
     * 体組成の出力順と利用者設定によるマスクを確認する。
     *
     * @param mask
     *     登録直後のCSVのマスク設定
     * @param jdbc
     *     専用MySQLへの接続
     * @throws Exception
     *     ファイル出力に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    @Sql("/fixtures/dashboard-reference.sql")
    void exportsOptionalComposition(boolean mask, @Autowired JdbcTemplate jdbc) throws Exception {
        jdbc.update("""
                UPDATE HEALTH_INFO SET BODY_FAT_PERCENTAGE = 20, MUSCLE_MASS = 32, WAIST_CIRCUMFERENCE = 80
                WHERE SEQ_HEALTH_INFO_ID = 82002
                """);
        jdbc.update("UPDATE HEALTH_INFO_FILE_SETTING SET MASK_FLAG = ? WHERE SEQ_USER_ID = 42", mask);
        var form = new HealthInfoForm();
        form.setSeqHealthInfoId(82002L);
        session.setAttribute("healthInfoForm", form);
        String suffix = mask ? ",****,****,****,****,****" : ",20.000,32.000,80.000,12.200,48.800";
        mvc.perform(get("/healthinfo/csvdownload"))
                .andExpect(content().string(endsWith(suffix)));
    }

    /**
     * 登録直後の出力にはセッションの1件だけを使用し、要求パラメーターで対象を変更させない。
     *
     * @throws Exception
     *     ファイル出力に失敗した場合
     */
    @Test
    @Sql("/fixtures/dashboard-reference.sql")
    void exportsOnlyTheRegisteredMeasurement() throws Exception {
        var form = new HealthInfoForm();
        form.setSeqHealthInfoId(82002L);
        session.setAttribute("healthInfoForm", form);
        mvc.perform(get("/healthinfo/csvdownload").param("seqHealthInfoId", "82005"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Content-Disposition",
                        matchesPattern(
                                "attachment; filename=healthInfoRegist_[0-9]{14}\\.csv")))
                .andExpect(
                        content().string("42,****,****,****,****,2024/02/29 00:00:00"));
        // 単票Excelは設計1.1の通りヘッダー指定に連動してマスクする。
        assertWorkbook("/healthinfo/exceldownload", 1, "170.000");
        verifyNoInteractions(s3);
    }

    /**
     * 未検索・未登録のセッションや他人の登録IDからファイルを出力させない。
     *
     * @param format
     *     ダウンロード形式
     * @throws Exception
     *     画面要求に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "csvdownload", "exceldownload" })
    @Sql("/fixtures/dashboard-reference.sql")
    void refusesDownloadsWithoutAnOwnedTarget(String format) throws Exception {
        for (String path : List.of("/healthinforeference/", "/healthinfo/")) {
            mvc.perform(get(path + format))
                    .andExpect(view().name("error/index"))
                    .andExpect(request().attribute("errorMessage", endsWith("(DW0026)")))
                    .andExpect(header().doesNotExist("Content-Disposition"));
        }
        var form = new HealthInfoForm();
        form.setSeqHealthInfoId(82005L);
        session.setAttribute("healthInfoForm", form);
        mvc.perform(get("/healthinfo/" + format))
                .andExpect(view().name("error/index"))
                .andExpect(request().attribute("errorMessage", endsWith("(DW0026)")))
                .andExpect(header().doesNotExist("Content-Disposition"));
        verifyNoInteractions(s3);
    }

    /**
     * MockMvcが省略するサーブレットのサイズ検査を、実際のログインとmultipart送信で確認する。
     *
     * @param port
     *     ループバック上の一時ポート
     * @param context
     *     セッション設定の適用先
     * @param limits
     *     アプリケーションに適用されるサイズ上限
     * @param encoder
     *     ログイン用のパスワードエンコーダー
     * @throws Exception
     *     ローカルサーバーとの通信に失敗した場合
     */
    @Test
    void enforcesMultipartLimitBeforeStorage(@LocalServerPort int port,
            @Autowired WebApplicationContext context,
            @Autowired MultipartConfigElement limits,
            @Autowired PasswordEncoder encoder) throws Exception {
        assertEquals(30, context.getServletContext().getSessionTimeout());
        assertEquals(1024 * 1024, limits.getMaxFileSize());
        assertEquals(10 * 1024 * 1024, limits.getMaxRequestSize());
        var dashboardUserInfo = new DashboardUserInfo();
        dashboardUserInfo.setSeqUserId(42L);
        dashboardUserInfo.setMailAddress("member@example.test");
        dashboardUserInfo.setPassword(encoder.encode("Example123"));
        dashboardUserInfo.setPasswordExpire(LocalDate.of(2099, 1, 1));
        dashboardUserInfo.setDeleteFlag(false);
        when(dashboardUserService.findByMailAddress(dashboardUserInfo.getMailAddress()))
                .thenReturn(Optional.of(dashboardUserInfo));
        when(dashboardUserRecoverySearchService.findLoginVersion(42L, dashboardUserInfo.getPassword(), dashboardUserInfo.getMailAddress())).thenReturn(3L);

        var base = URI.create("http://127.0.0.1:" + port);
        var cookies = new CookieManager();
        try (var client = HttpClient.newBuilder().cookieHandler(cookies)
                .build()) {
            String csrf = readToken(client, base.resolve("/login"));
            String anonymousId = cookies.getCookieStore().getCookies().getFirst().getValue();
            var login = HttpRequest.newBuilder(base.resolve("/login"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header("X-CSRF-TOKEN", csrf)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "mailAddress=member%40example.test&password=Example123"))
                    .build();
            var loggedIn = client.send(login, HttpResponse.BodyHandlers.discarding());
            assertEquals(302, loggedIn.statusCode());
            String cookie = loggedIn.headers().firstValue("Set-Cookie").orElseThrow();
            assertTrue(cookie.startsWith("JSESSIONID="));
            assertFalse(cookie.contains(anonymousId));
            assertTrue(cookie.contains("HttpOnly"));
            assertTrue(cookie.contains("SameSite=Lax"));
            assertFalse(cookie.contains("Secure"));
            assertTrue(loggedIn.headers().firstValue("Location").orElseThrow()
                    .endsWith("/top"));
            String uploadToken = readToken(client, base.resolve("/healthinfofile/input"));
            // 列数違いの1行を上限ちょうどまで埋める。上限内のときだけCSVの形式検証まで到達する。
            String data = "1".repeat(Math.toIntExact(limits.getMaxFileSize()));
            for (int extra = 0; extra <= 1; extra++) {
                String body = "--limit\r\nContent-Disposition: form-data; name=\"multipartFile\"; filename=\"test.csv\""
                        + "\r\nContent-Type: text/csv\r\n\r\n" + data + "1".repeat(extra)
                        + "\r\n--limit--\r\n";
                var upload = HttpRequest
                        .newBuilder(base.resolve("/healthinfofile/confirm"))
                        .timeout(Duration.ofSeconds(10))
                        .header("X-CSRF-TOKEN", uploadToken)
                        .header("Content-Type", "multipart/form-data; boundary=limit")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
                var result = client.send(upload, HttpResponse.BodyHandlers.ofString());
                if (extra == 0) {
                    assertTrue(result.body().contains("(CW0013)"));
                } else {
                    assertEquals(413, result.statusCode());
                }
            }
        }
        verifyNoInteractions(s3, api, apiLogComponent, ses);
    }

    /**
     * CSVの未選択、列数違い、数値不正を保存前に拒否する。
     *
     * @throws Exception
     *     ファイル送信に失敗した場合
     */
    @Test
    void rejectsInvalidFilesBeforeStorage() throws Exception {
        String path = "/healthinfofile/confirm";
        mvc.perform(multipart(path).with(csrf()))
                .andExpect(view().name("healthinfofile/input"))
                .andExpect(model().attributeHasFieldErrors("healthInfoFileForm",
                        "multipartFile"));
        var invalidCsv = List.of("42,170", "42,170,", "42,170,65,", "\n", "42,170,\"65");
        for (String row : List.of("42,170", "42,170,", "42,170,65,", "\n", "42,170,\"65",
                "42,,65", "42,bad,65", "42,170,65,100,,", "42,170,65,,66,",
                "42,170,65,,,0", "42,170,65,1.0001,,", "42,170,65,,,abc")) {
            var file = new MockMultipartFile("multipartFile", "test.csv", "text/csv",
                    ("42,170,65\n" + row).getBytes(StandardCharsets.UTF_8));
            mvc.perform(multipart(path).file(file).with(csrf()))
                    .andExpect(view().name("error/index"))
                    .andExpect(request().attribute("errorMessage",
                            endsWith(
                                    invalidCsv.contains(row) ? "(CW0013)" : "(DW0026)")));
        }
        assertNull(session.getAttribute(FILE_KEY));
        verifyNoInteractions(s3, api, apiLogComponent, ses);
    }

    /**
     * 別ユーザの最初の行だけを入力欄に示し、同じセッションで修正後のCSVを登録できる。
     *
     * @throws Exception
     *     ファイル送信または登録に失敗した場合
     */
    @Test
    void showsFirstInvalidOwnerAndAcceptsCorrectedUpload() throws Exception {
        session.setAttribute(FILE_KEY, "previous.csv");
        var file = new MockMultipartFile("multipartFile", "test.csv", "text/csv",
                "42,170,65\r\n987654321,171,64\r\n876543210,172,63".getBytes(StandardCharsets.UTF_8));
        var result = mvc.perform(multipart("/healthinfofile/confirm").file(file).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("healthinfofile/input"))
                .andExpect(model().attributeHasFieldErrors("healthInfoFileForm", "multipartFile"))
                .andExpect(model().attributeDoesNotExist("modelList", "count"))
                .andReturn();
        var document = Jsoup.parse(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("2行目のユーザIDが不正です。", document.select("#multipartFile-error:not([hidden])").text());
        assertFalse(document.text().contains("987654321"));
        assertFalse(document.text().contains("876543210"));
        assertEquals(1, document.select("form[action$=/healthinfofile/confirm] input[type=file]").size());
        assertNull(session.getAttribute(FILE_KEY));
        mvc.perform(post("/healthinfofile/complete").with(csrf()))
                .andExpect(view().name("error/index"))
                .andExpect(request().attribute("errorMessage", endsWith("(DW0031)")));
        verifyNoInteractions(s3, api, apiLogComponent, ses);

        String csv = "42,170,65\r\n42,171,64,20.125,31,80\r\n42,172,63,,30,";
        String key = confirmUpload(csv, csv);
        when(healthApiKeyService.issueRegistration(42L)).thenReturn("first", "second", "third");
        when(api.callApi(any(), any())).thenReturn(new HealthInfoRegistApiResponse());
        mvc.perform(post("/healthinfofile/complete").with(csrf())
                .param(MultiSubmitToken.TOKEN_NAME, uploadToken))
                .andExpect(view().name("healthinfofile/complete"))
                .andExpect(content().string(containsString("健康情報を一括登録しました。")));
        verify(s3).getS3ObjectByKey(key);
        verify(healthApiKeyService, times(3)).issueRegistration(42L);
        verify(api, times(3)).callApi(any(), any());
        verify(s3).removeS3ObjectByKeys(key);
        assertNull(session.getAttribute(FILE_KEY));
    }

    /**
     * 確認後に保存先から取得したCSVが空または他人の行を含むときは再検証で登録を止める。
     *
     * @param data
     *     再取得したファイル内容
     * @throws Exception
     *     画面要求に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "", "43,170,65", "42,170,65\n42,170,65,,66," })
    void validatesStoredRowsAgainBeforeCallingApi(String data) throws Exception {
        String key = confirmUpload("42,170,65", data);
        mvc.perform(post("/healthinfofile/complete").with(csrf())
                .param(MultiSubmitToken.TOKEN_NAME, uploadToken))
                .andExpect(view().name("error/index"))
                .andExpect(request().attribute("errorMessage", endsWith("(DW0026)")));
        mvc.perform(post("/healthinfofile/complete").with(csrf())
                .param(MultiSubmitToken.TOKEN_NAME, uploadToken))
                .andExpect(view().name("error/index"))
                .andExpect(request().attribute("errorMessage", endsWith("(DW0031)")));
        verify(s3).getS3ObjectByKey(key);
        verify(s3, never()).removeS3ObjectByKeys(any(String[].class));
        verifyNoInteractions(api, apiLogComponent, ses);
    }

    /**
     * 最初の確定が保存先からの読込中でも、同じ確認画面からの二度目の確定は登録前に拒否する。
     *
     * @throws Exception
     *     並行した確定の実行に失敗した場合
     */
    @Test
    void consumesUploadBeforeConcurrentRegistration() throws Exception {
        String csv = "42,170,65";
        String key = confirmUpload(csv, csv);
        when(healthApiKeyService.issueRegistration(42L)).thenReturn("first", "second", "third");
        when(api.callApi(any(), any())).thenReturn(new HealthInfoRegistApiResponse());
        var started = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        when(s3.getS3ObjectByKey(key)).thenAnswer(invocation -> {
            started.countDown();
            assertTrue(resume.await(10, TimeUnit.SECONDS));
            return new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8));
        });
        try (var executor = Executors.newSingleThreadExecutor()) {
            var first = executor.submit(() -> mvc.perform(post("/healthinfofile/complete")
                    .with(csrf()).param(MultiSubmitToken.TOKEN_NAME, uploadToken))
                    .andExpect(view().name("healthinfofile/complete")));
            try {
                assertTrue(started.await(10, TimeUnit.SECONDS));
                mvc.perform(post("/healthinfofile/complete").with(csrf())
                        .param(MultiSubmitToken.TOKEN_NAME, uploadToken))
                        .andExpect(view().name("error/index"))
                        .andExpect(request().attribute("errorMessage", endsWith("(DW0031)")));
            } finally {
                resume.countDown();
            }
            first.get(10, TimeUnit.SECONDS);
        }
        verify(s3).getS3ObjectByKey(key);
        verify(api).callApi(any(), any());
        verify(s3).removeS3ObjectByKeys(key);
    }

    /**
     * 一括登録の全件失敗時は成功を表示せず、再調査用のファイルを残す。
     *
     * @throws Exception
     *     画面要求に失敗した場合
     */
    @Test
    void retainsTheUploadWhenRegistrationFails() throws Exception {
        String key = confirmUpload("42,170,65", "42,170,65");
        when(healthApiKeyService.issueRegistration(42L)).thenReturn("first", "second", "third");
        var failure = new HealthInfoRegistApiResponse();
        failure.setResultType(ResultType.FAILURE);
        when(api.callApi(any(), any())).thenReturn(failure);
        var result = mvc.perform(post("/healthinfofile/complete").with(csrf())
                .param(MultiSubmitToken.TOKEN_NAME, uploadToken))
                .andExpect(view().name("healthinfofile/complete")).andReturn();
        var document = Jsoup.parse(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("健康情報一括登録結果", document.title());
        assertTrue(document.select("[role=alert]").text().contains("全件の登録に失敗しました。"));
        assertTrue(document.text().contains("登録成功 0 件 / 登録失敗 1 件"));
        assertFalse(document.text().contains("健康情報を一括登録しました。"));
        verify(api).callApi(any(), any());
        verify(s3).getS3ObjectByKey(key);
        assertEquals(key, FILE_KEY + "/" + session.getAttribute(FILE_KEY));
        verify(s3, never()).removeS3ObjectByKeys(any(String[].class));
        verifyNoInteractions(ses);
    }

    /**
     * 成否が混在する場合は件数と再登録前の確認先を表示し、ファイルを残す。
     *
     * @throws Exception
     *     画面要求に失敗した場合
     */
    @Test
    void reportsPartialRegistrationAndOffersToCheckTheResults() throws Exception {
        String csv = "42,170,65\n42,171,64";
        String key = confirmUpload(csv, csv);
        when(healthApiKeyService.issueRegistration(42L)).thenReturn("first", "second", "third");
        var failure = new HealthInfoRegistApiResponse();
        failure.setResultType(ResultType.FAILURE);
        when(api.callApi(any(), any())).thenReturn(new HealthInfoRegistApiResponse(), failure);
        var result = mvc.perform(post("/healthinfofile/complete").with(csrf())
                .param(MultiSubmitToken.TOKEN_NAME, uploadToken))
                .andExpect(view().name("healthinfofile/complete")).andReturn();
        var document = Jsoup.parse(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals("健康情報一括登録結果", document.select("h1").text());
        assertTrue(document.select("[role=alert]").text().contains("一部の行で登録に失敗しました。"));
        assertTrue(document.text().contains("登録成功 1 件 / 登録失敗 1 件"));
        assertFalse(document.text().contains("健康情報を一括登録しました。"));
        assertTrue(document.text().contains("再登録の前に"));
        assertTrue(document.select("main a[href$=/healthinforeference/index]").hasText());
        verify(healthApiKeyService, times(2)).issueRegistration(42L);
        verify(api, times(2)).callApi(any(), any());
        assertEquals(key, FILE_KEY + "/" + session.getAttribute(FILE_KEY));
        verify(s3, never()).removeS3ObjectByKeys(any(String[].class));
        verifyNoInteractions(ses);
    }

    /**
     * 保存障害時はファイル名をセッションに残さず、後続の登録を行わない。
     *
     * @throws Exception
     *     ファイル送信に失敗した場合
     */
    @Test
    void doesNotConfirmAnUploadAfterStorageFailure() throws Exception {
        var file = new MockMultipartFile("multipartFile", "test.csv", "text/csv",
                "42,170,65".getBytes(StandardCharsets.UTF_8));
        doThrow(new SystemException(CommonErrorCode.AWS_S3_UPLOAD_ERROR, "offline"))
                .when(s3).putFile(anyString(), same(file));
        mvc.perform(multipart("/healthinfofile/confirm").file(file).with(csrf()))
                .andExpect(view().name("error/index"))
                .andExpect(request().attribute("errorMessage", endsWith("(CE0028)")))
                .andExpect(model().attributeDoesNotExist("modelList"));
        assertNull(session.getAttribute(FILE_KEY));
        verifyNoInteractions(api, apiLogComponent, ses);
    }

    /**
     * ダウンロードしたExcelを開き、出力件数と先頭行のマスク状態・登録日時を確認する。
     *
     * @param path
     *     ダウンロード先
     * @param count
     *     期待する出力件数
     * @param height
     *     先頭の身長欄に表示する値
     * @throws Exception
     *     Excelの取得または読込に失敗した場合
     */
    private void assertWorkbook(String path, int count, String height) throws Exception {
        var response = mvc.perform(get(path).param("seqUserId", "43"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=sample.xlsx"))
                .andReturn().getResponse();
        try (var workbook = new XSSFWorkbook(
                new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(count, sheet.getPhysicalNumberOfRows());
            assertEquals(height, sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals(count == 1 ? "2024/02/29 00:00:00" : "2024/02/29 23:59:59",
                    sheet.getRow(0).getCell(4).getStringCellValue());
        }
    }

    /**
     * 組み込みサーバーのフォームから同一セッションで送るCSRFトークンを取得する。
     *
     * @param client
     *     セッションを保持するクライアント
     * @param uri
     *     フォームの表示先
     * @return 送信用トークン
     * @throws Exception
     *     画面の取得に失敗した場合
     */
    private String readToken(HttpClient client, URI uri) throws Exception {
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        var input = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"")
                .matcher(response.body());
        assertTrue(input.find());
        return input.group(1);
    }

    /**
     * 正常なCSVを確認し、確定時に読み直すデータを指定する。
     *
     * @param upload
     *     確認時に送信するCSV
     * @param data
     *     保存先から返すCSV
     * @return 本人のファイル保存キー
     * @throws Exception
     *     確認に失敗した場合
     */
    private String confirmUpload(String upload, String data) throws Exception {
        var file = new MockMultipartFile("multipartFile", "test.csv", "text/csv",
                upload.getBytes(StandardCharsets.UTF_8));
        int count = Math.toIntExact(upload.lines().count());
        var confirmation = mvc.perform(multipart("/healthinfofile/confirm").file(file).with(csrf()))
                .andExpect(view().name("healthinfofile/confirm"))
                .andExpect(model().attribute("count", count))
                .andExpect(model().attribute("modelList", hasSize(count))).andReturn();
        uploadToken = Jsoup.parse(confirmation.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .select("form[action=/healthinfofile/complete] input[name=multiSubmitToken]").val();
        assertFalse(uploadToken.isBlank());
        String key = FILE_KEY + "/" + session.getAttribute(FILE_KEY);
        verify(s3).putFile(key, file);
        when(s3.getS3ObjectByKey(key)).thenReturn(
                new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)));
        return key;
    }
}
