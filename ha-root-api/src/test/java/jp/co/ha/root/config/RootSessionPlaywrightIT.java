package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.dashboarduser.service.DashboardUserEditService;
import jp.co.ha.business.dashboarduser.service.DashboardUserListService;
import jp.co.ha.business.user.service.RootUserQueryService;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.root.Application;

/**
 * local の管理画面と管理 API を実際の HTTP ポートで接続する。<br>
 * 認証、権限確認、セッション、CORS、CSRF と専用 MySQL 上の運用概要を検証する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.datasource.url=jdbc:tc:mysql:9.7.4.1-work3g.1:///root_browser",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=",
        "spring.datasource.password=",
        "spring.datasource.hikari.minimum-idle=1",
        "spring.flyway.enabled=true",
        "logging.level.jp.co.ha=OFF"
})
@ActiveProfiles("local")
@MockitoBean(types = SlackApiComponent.class)
public class RootSessionPlaywrightIT {

    /** 架空の管理者と照会・更新権限 */
    @MockitoBean
    private RootUserQueryService rootUserQueryService;
    /** 画面に表示する一般利用者 */
    @MockitoBean
    private DashboardUserListService dashboardUserListService;
    /** 更新と再照会で同じテストデータを使う。 */
    @MockitoBean
    private DashboardUserEditService dashboardUserEditService;

    /**
     * ブラウザーからログインし、運用概要、再読み込み後の更新とログアウトを確認する。
     *
     * @param port
     *     管理 API の起動ポート
     * @param encoder
     *     テスト用パスワードのエンコーダー
     * @param jdbc
     *     運用概要の検証に使う専用 MySQL の接続
     * @throws Exception
     *     ブラウザーを起動できない場合
     */
    @Test
    void updatesWithRestoredSession(@LocalServerPort int port, @Autowired PasswordEncoder encoder,
            @Autowired JdbcTemplate jdbc) throws Exception {
        assertTrue(port > 0);
        insertOverviewData(jdbc);
        String password = UUID.randomUUID().toString();
        var admin = new RootLoginInfo();
        admin.setSeqRootLoginInfoId(42L);
        admin.setPassword(encoder.encode(password));
        admin.setPasswordExpire(LocalDate.MAX);
        admin.setDeleteFlag(false);
        when(rootUserQueryService.findById(42L)).thenReturn(Optional.of(admin));
        when(rootUserQueryService.findWithRolesById(42L)).thenReturn(List.of(
                new CompositeRootUserInfo(42L, 1L, 2L, false, admin.getPassword(), LocalDate.MAX, null,
                        "01", "照会", null, null),
                new CompositeRootUserInfo(42L, 1L, 2L, false, admin.getPassword(), LocalDate.MAX, null,
                        "02", "更新", null, null)));

        var user = new CompositeUser();
        user.setSeqUserId(21L);
        user.setMailAddress("before@example.invalid");
        user.setPasswordExpire(LocalDate.of(2028, 1, 2));
        user.setDeleteFlag(false);
        user.setHeaderFlag(false);
        user.setFooterFlag(false);
        user.setMaskFlag(false);
        user.setEnclosureCharFlag(false);
        when(dashboardUserListService.findAll(any())).thenReturn(List.of(user));
        when(dashboardUserListService.count()).thenReturn(1L);
        when(dashboardUserEditService.edit(any())).thenAnswer(call -> {
            DashboardUserInfo edit = call.getArgument(0);
            if (!user.getSeqUserId().equals(edit.getSeqUserId())) {
                return false;
            }
            user.setMailAddress(edit.getMailAddress());
            return true;
        });

        var browser = new ProcessBuilder("node", "node_modules/@playwright/test/cli.js", "test",
                "--config=playwright.local.config.mjs");
        browser.directory(Path.of("../ha-root-front").toFile());
        browser.environment().put("ROOT_E2E_PASSWORD", password);
        browser.environment().put("NUXT_PUBLIC_API_BASE_URL", "http://localhost:" + port + "/api/root/");
        var process = browser.redirectErrorStream(true).start();
        try (var output = process.inputReader(StandardCharsets.UTF_8)) {
            // 子プロセスの出力は Surefire を経由し、リクエストや入力値を含まない集計だけを残す。
            output.lines().filter(line -> line.matches("\\s*\\d+ (passed|failed|timed out).*"))
                    .forEach(System.out::println);
            assertEquals(0, process.waitFor(), "管理画面と管理 API の結合テスト失敗");
        } finally {
            process.destroy();
        }
        verify(dashboardUserEditService).edit(any());
        assertEquals("after@example.invalid", user.getMailAddress());
    }

    /**
     * 運用概要の全領域を実際の Mapper 経由で取得できるよう、架空の当日分を登録する。
     *
     * @param jdbc
     *     Flyway 適用済みのテスト専用接続
     */
    private void insertOverviewData(JdbcTemplate jdbc) {
        var today = LocalDate.now(ZoneId.of("Asia/Tokyo")).atStartOfDay();
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE) VALUES (21, ?, 'before@example.invalid', '2099-01-01', ?, ?)
                """, UUID.randomUUID().toString(), today, today);
        jdbc.update("""
                INSERT INTO HEALTH_INFO (SEQ_USER_ID, HEIGHT, WEIGHT, BMI, STANDARD_WEIGHT,
                    HEALTH_INFO_REG_DATE, SEQ_BMI_RANGE_MT_ID, REG_DATE, UPDATE_DATE)
                VALUES (21, 170, 62, 21.45, 63.58, ?, 2, ?, ?)
                """, today, today, today);
        jdbc.update("""
                INSERT INTO INQUIRY_MANAGEMENT (SEQ_USER_ID, S3_KEY, INQUIRY_STATUS, TITLE, REG_DATE, UPDATE_DATE)
                VALUES (21, 'unused', '00', '動作確認の問い合わせ', ?, ?)
                """, today, today);
        jdbc.update("""
                INSERT INTO API_LOG (TRANSACTION_ID, API_NAME, HTTP_METHOD, URL, HTTP_STATUS,
                    REQUEST_DATE, REG_DATE, UPDATE_DATE)
                VALUES ('test', '確認用API', 'GET', '/test', 599, ?, ?, ?)
                """, today, today, today);
        jdbc.update("""
                INSERT INTO BATCH_JOB_INSTANCE (JOB_INSTANCE_ID, JOB_NAME) VALUES (1, '確認用ジョブ')
                """);
        jdbc.update("""
                INSERT INTO BATCH_JOB_EXECUTION (JOB_EXECUTION_ID, JOB_INSTANCE_ID, STATUS, CREATE_TIME,
                    START_TIME, END_TIME) VALUES (1, 1, 'FAILED', ?, ?, ?)
                """, today, today, today);
    }
}
