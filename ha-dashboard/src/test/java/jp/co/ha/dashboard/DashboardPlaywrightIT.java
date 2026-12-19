package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.healthinfoapp.service.HealthInfoRegistService;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.component.BreathingCapacityApiComponent;
import jp.co.ha.business.component.CalorieApiComponent;
import jp.co.ha.business.component.InquiryComponent;
import jp.co.ha.business.component.NewsComponent;
import jp.co.ha.business.dto.BreathingCapacityResult;
import jp.co.ha.business.dto.CalorieCalcResult;
import jp.co.ha.business.dto.NewsDto;
import jp.co.ha.business.healthInfo.type.GenderType;
import jp.co.ha.business.recovery.AccountRecoveryService;
import jp.co.ha.business.recovery.AccountRecoveryService.ConfirmedPassword;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.RecoveryMailQueueService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.db.entity.InquiryTypeMt;

/**
 * 専用MySQLと実際の認証チェーンを使うDashboardをPlaywrightの実行中だけ公開する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@DashboardMySqlTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@MockitoBean(types = { ApiLogComponent.class, AwsSesComponent.class })
public class DashboardPlaywrightIT {

    /** 照会CSVとブラウザーの一時出力をテスト終了時に破棄する。 */
    @TempDir
    static Path temporaryDirectory;
    /** メールアドレス用の外部鍵を参照しないための代替 */
    @MockitoBean
    private AesCrypter crypter;
    /** 一括登録ファイルの保存先 */
    @MockitoBean
    private AwsS3Component storage;
    /** 登録APIへのHTTP通信の代替 */
    @MockitoBean
    private HealthInfoRegistApi api;
    /** 外部の基礎健康情報計算APIの代替 */
    @MockitoBean
    private BasicHealthInfoCalcApiComponent calculator;
    /** お知らせの取得元を固定し、表示時の無害化と開閉は実際の画面で検証する。 */
    @MockitoBean
    private NewsComponent news;
    /** カロリー計算の外部通信を置き換える。 */
    @MockitoBean
    private CalorieApiComponent calories;
    /** 肺活量計算の外部通信を置き換える。 */
    @MockitoBean
    private BreathingCapacityApiComponent breathing;
    /** 問い合わせの選択肢を固定し、保存・通知をテスト環境内に限定する。 */
    @MockitoBean
    private InquiryComponent inquiry;
    /** 回復用メールを実際には配信しない。 */
    @MockitoBean
    private RecoveryMailQueueService recoveryMail;
    /** 架空の回復リンクと確認画面に必要な情報を用意する。 */
    @MockitoBean
    private AccountRecoveryService recovery;

    /**
     * ブラウザーの接続先とファイル出力をローカルに限定する。
     *
     * @param registry
     *     テスト用設定
     */
    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        registry.add("server.address", () -> "127.0.0.1");
        registry.add("reference.file.path", () -> temporaryDirectory.toString());
        registry.add("logging.level.jp.co.ha", () -> "OFF");
    }

    /**
     * 外部通信とお知らせの取得を置き換え、ブラウザーの終了コードを検証する。
     *
     * @param port
     *     組み込みサーバーのポート
     * @param service
     *     登録APIの利用判定と保存処理
     * @throws Exception
     *     テストデータの準備またはプロセスの実行に失敗した場合
     */
    @Test
    void runsBrowsers(@LocalServerPort int port,
            @Autowired HealthInfoRegistService service) throws Exception {
        when(crypter.encrypt(anyString())).thenAnswer(call -> call.getArgument(0));
        when(crypter.decrypt(anyString())).thenAnswer(call -> call.getArgument(0));
        var uploads = new ConcurrentHashMap<String, byte[]>();
        doAnswer(call -> {
            MultipartFile file = call.getArgument(1);
            uploads.put(call.getArgument(0), file.getBytes());
            return null;
        }).when(storage).putFile(anyString(), any(MultipartFile.class));
        when(storage.getS3ObjectByKey(anyString())).thenAnswer(
                call -> new ByteArrayInputStream(uploads.remove(call.getArgument(0))));
        configureRegistration(service);
        when(calories.calc(any())).thenReturn(new CalorieCalcResult(30, GenderType.MALE,
                new BigDecimal("170"), new BigDecimal("65"), new BigDecimal("500"),
                new BigDecimal("1200"), new BigDecimal("1700")));
        when(breathing.calc(any())).thenReturn(new BreathingCapacityResult(30, GenderType.MALE,
                new BigDecimal("170"), new BigDecimal("3000"), new BigDecimal("90")));
        var category = new InquiryTypeMt();
        category.setInquiryType("1");
        category.setName("操作方法");
        when(inquiry.getInquiryTypeMtList()).thenReturn(List.of(category));
        var grant = new RecoveryGrant(12L, 34L, 0L,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(15));
        when(recoveryMail.allowLinkCheck(anyString())).thenReturn(true);
        when(recovery.openLink(12L, "example-link")).thenReturn(grant);
        when(recovery.preparePassword(eq(grant), anyString()))
                .thenReturn(new ConfirmedPassword("recovery@example.test", "test-only"));
        var article = new NewsDto();
        article.setSeqNewsInfoId(1L);
        article.setDate("2026-01-01");
        article.setTitle("<em>テスト用のお知らせ</em>");
        article.setDetail("<p><strong x-data='newsItem'>詳細本文</strong></p>"
                + "<a href='https://example.test/info'>案内</a><a href='/info'>相対</a>");
        when(news.getNewsList(any())).thenReturn(List.of(article));
        when(news.count()).thenReturn(1L);

        var command = new ProcessBuilder("node", "node_modules/@playwright/test/cli.js", "test");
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
     * @param service
     *     登録APIの業務処理
     * @throws BaseException
     *     APIの代替処理の準備に失敗した場合
     */
    private void configureRegistration(HealthInfoRegistService service) throws BaseException {
        var calculation = new BasicHealthInfoCalcApiResponse();
        var values = new BasicHealthInfoCalcApiResponse.BasicHealthInfo();
        values.setBmi(new BigDecimal("22.491"));
        values.setStandardWeight(new BigDecimal("63.580"));
        calculation.setBasicHealthInfo(values);
        when(calculator.callBasicHealthInfoCalcApi(any(), any())).thenReturn(calculation);
        when(api.callApi(any(), any())).thenAnswer(call -> {
            HealthInfoRegistApiRequest request = call.getArgument(0);
            ApiConnectInfo connection = call.getArgument(1);
            String[] path = connection.getUrlSupplier().get().split("/");
            request.setSeqUserId(Long.valueOf(path[path.length - 2]));
            request.setApiKey(connection.getHeaderMap().get(ApiConnectInfo.X_API_KEY));
            service.checkRequest(request);
            var response = new HealthInfoRegistApiResponse();
            service.execute(request, response);
            response.setResultType(ResultType.SUCCESS);
            return response;
        });
    }
}
