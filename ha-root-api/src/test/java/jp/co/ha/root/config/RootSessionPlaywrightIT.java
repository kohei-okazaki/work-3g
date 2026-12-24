package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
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
import jp.co.ha.root.contents.inquiry.service.InquiryNoticeApiService;
import jp.co.ha.root.contents.top.service.TopApiService;

/**
 * local の管理画面と管理 API を実際の HTTP ポートで接続する。
 * 認証、権限確認、セッション、CORS、CSRF はアプリの処理を通す。
 *
 * @version 1.0.0
 */
@Tag("integration")
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.datasource.url=jdbc:h2:mem:root_browser",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "logging.level.jp.co.ha=OFF"
})
@ActiveProfiles("local")
@MockitoBean(types = { SlackApiComponent.class, TopApiService.class, InquiryNoticeApiService.class })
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
     * ブラウザーからログインし、再読み込み後の更新とログアウトを確認する。
     *
     * @param port
     *     管理 API の起動ポート
     * @param encoder
     *     テスト用パスワードのエンコーダー
     * @throws Exception
     *     ブラウザーを起動できない場合
     */
    @Test
    void updatesWithRestoredSession(@LocalServerPort int port, @Autowired PasswordEncoder encoder) throws Exception {
        assertEquals(8082, port);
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
}
