package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityResult;
import jp.co.ha.business.breathingcapacity.service.BreathingCapacityCalculationService;
import jp.co.ha.business.calorie.dto.CalorieCalcResult;
import jp.co.ha.business.calorie.service.CalorieCalculationService;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.healthinfo.service.HealthRegistrationService;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;
import jp.co.ha.business.recovery.service.DashboardUserRecoveryService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.db.entity.InquiryTypeMt;

/**
 * 専用MySQLと実際の認証チェーンを使うDashboardをPlaywrightの実行中だけ公開する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@DashboardMySqlTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(DashboardPlaywrightIT.CaptureConfiguration.class)
@MockitoBean(types = ApiLogComponent.class)
public class DashboardPlaywrightIT {

    /** 照会CSVとブラウザーの一時出力をテスト終了時に破棄する。 */
    @TempDir
    static Path temporaryDirectory;
    /** テスト専用メールボックスへの配送 */
    @MockitoBean
    private AwsSesComponent ses;
    /** メールアドレス用の外部鍵を参照しないための代替 */
    @MockitoBean
    private AesCrypter crypter;
    /** 一括登録ファイルの保存先 */
    @MockitoBean
    private AwsS3Component s3;
    /** 登録APIへのHTTP通信の代替 */
    @MockitoBean
    private HealthInfoRegistApi api;
    /** 外部の基礎健康情報計算APIの代替 */
    @MockitoBean
    private BasicHealthInfoCalcApiComponent basicHealthInfoCalcApiComponent;
    /** お知らせの取得元を固定し、表示時の無害化と開閉は実際の画面で検証する。 */
    @MockitoBean
    private NewsPublicationService newsPublicationService;
    /** カロリー計算の外部通信を置き換える。 */
    @MockitoBean
    private CalorieCalculationService calorieCalculationService;
    /** 肺活量計算の外部通信を置き換える。 */
    @MockitoBean
    private BreathingCapacityCalculationService breathingCapacityCalculationService;
    /** 問い合わせの選択肢を固定し、保存・通知をテスト環境内に限定する。 */
    @MockitoBean
    private InquiryManagementService inquiryManagementService;
    /** 回復用メールを実際には配信しない。 */
    @MockitoBean
    private RecoveryMailQueueService recoveryMailQueueService;
    /** 架空の回復リンクと確認画面に必要な情報を用意する。 */
    @MockitoBean
    private DashboardUserRecoveryService dashboardUserRecoveryService;

    /**
     * ブラウザーの接続先とファイル出力をローカルに限定する。通常は空きポートを使い、ローカル結合試験では dashboard.e2e.port でポートを指定できる。
     *
     * @param registry
     *     テスト用設定
     */
    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        // 全ブラウザーの架空の一般利用者を一つのループバックアドレスから登録する。
        registry.add("dashboard.registration.requests-per-source", () -> 200);
        registry.add("server.address", () -> "127.0.0.1");
        registry.add("server.port", () -> Integer.getInteger("dashboard.e2e.port", 0));
        registry.add("reference.file.path", () -> temporaryDirectory.toString());
        registry.add("logging.level.jp.co.ha", () -> "OFF");
    }

    /**
     * 外部通信とお知らせの取得を置き換え、ブラウザーの終了コードを検証する。
     *
     * @param port
     *     組み込みサーバーのポート
     * @param access
     *     API 利用判定
     * @param service
     *     登録APIの利用判定と保存処理
     * @throws Exception
     *     テストデータの準備またはプロセスの実行に失敗した場合
     */
    @Test
    @Sql("/fixtures/dashboard-food.sql")
    void runsBrowsers(@LocalServerPort int port,
            @Autowired HealthRegistrationService service, @Autowired HealthApiAccessService access) throws Exception {
        when(crypter.encrypt(anyString())).thenAnswer(call -> call.getArgument(0));
        when(crypter.decrypt(anyString())).thenAnswer(call -> call.getArgument(0));
        ConcurrentHashMap<String, byte[]> uploads = new ConcurrentHashMap<>();
        doAnswer(call -> {
            MultipartFile file = call.getArgument(1);
            uploads.put(call.getArgument(0), file.getBytes());
            return null;
        }).when(s3).putFile(anyString(), any(MultipartFile.class));
        when(s3.getS3ObjectByKey(anyString())).thenAnswer(
                call -> new ByteArrayInputStream(uploads.remove(call.getArgument(0))));
        configureRegistration(service, access);
        when(calorieCalculationService.calc(any())).thenReturn(new CalorieCalcResult(30, GenderType.MALE,
                new BigDecimal("170"), new BigDecimal("65"), new BigDecimal("500"),
                new BigDecimal("1200"), new BigDecimal("1700")));
        when(breathingCapacityCalculationService.calc(any()))
                .thenReturn(new BreathingCapacityResult(30, GenderType.MALE,
                new BigDecimal("170"), new BigDecimal("3000"), new BigDecimal("90")));
        var category = new InquiryTypeMt();
        category.setInquiryType("1");
        category.setName("操作方法");
        when(inquiryManagementService.getInquiryTypeMtList()).thenReturn(List.of(category));
        // 全ブラウザーの実行時間に依存しないよう、リンクを開いた時点で各試験の回復権限を発行する。
        var grants = ConcurrentHashMap.<RecoveryGrant>newKeySet();
        when(recoveryMailQueueService.allowLinkCheck(anyString())).thenReturn(true);
        when(dashboardUserRecoveryService.openLink(12L, "example-link")).thenAnswer(call -> {
            var grant = new RecoveryGrant(12L, 34L, 0L, LocalDateTime.now(ZoneOffset.UTC).plusMinutes(15));
            grants.add(grant);
            return grant;
        });
        when(dashboardUserRecoveryService.preparePassword(argThat(grants::contains), anyString()))
                .thenReturn(new ConfirmedPassword("recovery@example.test", "test-only"));
        var article = new NewsDto();
        article.setSeqNewsInfoId(1L);
        article.setDate("2026-01-01");
        article.setTitle("<em>テスト用のお知らせ</em>");
        article.setDetail("<p><strong x-data='newsItem'>詳細本文</strong></p>"
                + "<a href='https://example.test/info'>案内</a><a href='/info'>相対</a>");
        when(newsPublicationService.getNewsList(any())).thenReturn(List.of(article));
        when(newsPublicationService.count()).thenReturn(1L);

        var mailbox = Files.createDirectory(temporaryDirectory.resolve("mail"));
        when(ses.sendRegistrationCode(anyString(), anyString())).thenAnswer(call -> {
            String recipient = call.getArgument(0);
            assertTrue(recipient.matches("e2e[0-9a-f]{20}@example[.]test"));
            Files.writeString(mailbox.resolve(recipient), call.<String>getArgument(1));
            return AwsSesComponent.RecoveryDeliveryResult.ACCEPTED;
        });
        var command = new ProcessBuilder("node", "node_modules/@playwright/test/cli.js", "test");
        command.environment().put("DASHBOARD_MAILBOX", mailbox.toString());
        command.environment().put("DASHBOARD_PORT", Integer.toString(port));
        command.environment().put("DASHBOARD_OUTPUT", temporaryDirectory.resolve("browser").toString());
        var report = Path.of("target", "playwright.xml");
        Files.deleteIfExists(report);
        Process process = command.redirectErrorStream(true).start();
        try (var output = process.inputReader(StandardCharsets.UTF_8)) {
            output.lines().filter(line -> line.startsWith("[E2E]")).forEach(System.out::println);
            assertEquals(0, process.waitFor(), "Playwright失敗。target/playwright.xmlを確認してください");
            assertTrue(Files.size(report) > 0);
            assertTrue(uploads.isEmpty());
        } finally {
            process.destroyForcibly();
        }
    }

    /**
     * HTTPのパスとヘッダーから所有者とAPIキーを渡し、実際の登録サービスで保存する。
     *
     * @param access
     *     API 利用判定
     * @param service
     *     登録APIの業務処理
     * @throws BaseException
     *     APIの代替処理の準備に失敗した場合
     */
    private void configureRegistration(HealthRegistrationService service,
            HealthApiAccessService access) throws BaseException {
        var calculation = new BasicHealthInfoCalcApiResponse();
        var values = new BasicHealthInfoCalcApiResponse.BasicHealthInfo();
        values.setBmi(new BigDecimal("22.491"));
        values.setStandardWeight(new BigDecimal("63.580"));
        calculation.setBasicHealthInfo(values);
        when(basicHealthInfoCalcApiComponent.callBasicHealthInfoCalcApi(any(), any())).thenReturn(calculation);
        when(api.callApi(any(), any())).thenAnswer(call -> {
            HealthInfoRegistApiRequest request = call.getArgument(0);
            ApiConnectInfo connection = call.getArgument(1);
            String[] path = connection.getUrlSupplier().get().split("/");
            request.setSeqUserId(Long.valueOf(path[path.length - 2]));
            request.setApiKey(connection.getHeaderMap().get(ApiConnectInfo.X_API_KEY));
            access.checkApiUse(request.getSeqUserId(), request.getApiKey(), true);
            var response = new HealthInfoRegistApiResponse();
            var result = new HealthInfoRegistApiResponse.HealthInfo();
            // 撮影時だけ登録時刻を当日の正午に揃える。認証・有効期限の判定には適用しない。
            boolean capture = "dashboard".equals(System.getenv("HA_DOCS_CAPTURE"));
            try (var clock = capture ? mockStatic(DateTimeUtil.class, CALLS_REAL_METHODS) : null) {
                if (clock != null) {
                    var noon = LocalDateTime.now(ZoneId.of("Asia/Tokyo")).toLocalDate().atTime(12, 0);
                    clock.when(DateTimeUtil::getSysDate).thenReturn(noon);
                }
                var saved = service.register(request.getSeqUserId(), request.getHeight(),
                        request.getWeight(), request.getTransactionId(),
                        new BodyComposition(request.getBodyFatPercentage(), request.getMuscleMass(),
                                request.getWaistCircumference()));
                BeanUtil.copy(saved, result);
                result.setBodyFatMass(BodyComposition.fatMass(saved.getWeight(), saved.getBodyFatPercentage()));
                result.setLeanBodyMass(BodyComposition.leanMass(saved.getWeight(), saved.getBodyFatPercentage()));
            }
            response.setHealthInfo(result);
            response.setDashboardUserResponse(new HealthInfoRegistApiResponse.DashboardUserResponse(request.getSeqUserId()));
            response.setResultType(ResultType.SUCCESS);
            return response;
        });
    }

    /**
     * 設計書の撮影時に限り、AIの同意と分析の時刻を健康情報と同じ正午にそろえる。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "ha.docs.capture", havingValue = "dashboard")
    public static class CaptureConfiguration {

        /**
         * 認証・セッション管理の時刻には影響を与えない。
         *
         * @return 撮影当日の日本時間の正午を返す業務時計
         */
        @Bean
        @Primary
        Clock captureClock() {
            var zone = ZoneId.of("Asia/Tokyo");
            return Clock.fixed(LocalDate.now(zone).atTime(12, 0).atZone(zone).toInstant(), zone);
        }
    }
}
